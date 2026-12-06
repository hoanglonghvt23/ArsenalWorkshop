package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.PendingAirSupport;
import me.model.arsenalWorkshop.airsupport.runtime.StrikeOperation;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import me.model.arsenalWorkshop.airsupport.strike.StrikeProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyChestManager;
import me.model.arsenalWorkshop.airsupport.supply.SupplyDropProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyLootService;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.registry.SupplyDropRegistry;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point of the AirSupport module: accepts requests, runs the warning countdown and hands payloads
 * to the supply drop / strike processors. All state is touched from the main thread only.
 */
public final class AirSupportService {
    private static final int TICKS_PER_SECOND = 20;

    private final Server server;
    private final Logger logger;
    private final SupplyDropRegistry definitions;
    private final ActiveAirSupportRegistry active;
    private final RadioCooldownTracker cooldowns;
    private final ChunkTicketManager tickets;
    private final TargetValidator validator;
    private final RestrictionChecker restrictionChecker;
    private final SupplyLootService lootService;
    private final SupplyDropProcessor supplyProcessor;
    private final SupplyChestManager chestManager;
    private final StrikeProcessor strikeProcessor;
    private final ExplosiveRegistry explosiveRegistry;
    private final ItemResolver itemResolver;

    private volatile AirSupportSettings settings;

    public AirSupportService(
            Server server,
            Logger logger,
            SupplyDropRegistry definitions,
            ActiveAirSupportRegistry active,
            RadioCooldownTracker cooldowns,
            ChunkTicketManager tickets,
            TargetValidator validator,
            RestrictionChecker restrictionChecker,
            SupplyLootService lootService,
            SupplyDropProcessor supplyProcessor,
            SupplyChestManager chestManager,
            StrikeProcessor strikeProcessor,
            ExplosiveRegistry explosiveRegistry,
            ItemResolver itemResolver,
            AirSupportSettings settings
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.definitions = Objects.requireNonNull(definitions, "definitions");
        this.active = Objects.requireNonNull(active, "active");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
        this.tickets = Objects.requireNonNull(tickets, "tickets");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.restrictionChecker = Objects.requireNonNull(restrictionChecker, "restrictionChecker");
        this.lootService = Objects.requireNonNull(lootService, "lootService");
        this.supplyProcessor = Objects.requireNonNull(supplyProcessor, "supplyProcessor");
        this.chestManager = Objects.requireNonNull(chestManager, "chestManager");
        this.strikeProcessor = Objects.requireNonNull(strikeProcessor, "strikeProcessor");
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public AirSupportSettings getSettings() {
        return settings;
    }

    public void applySettings(AirSupportSettingsParser.Result parsed) {
        definitions.clear();
        for (SupplyDropDefinition definition : parsed.definitions()) definitions.register(definition);

        settings = parsed.settings();

        if (!settings.enabled()) return;

        for (AirSupportSettings.Strike strike : settings.strikes().values()) {
            if (explosiveTemplate(strike.explosiveId()) == null) {
                logger.severe("[AirSupport] strikes." + strike.id() + ".explosive_id '" + strike.explosiveId()
                        + "' is not an enabled explosive in explosive/explosive.yml. This strike will be rejected until it is configured.");
            }

            if (strike.cluster() != null && explosiveTemplate(strike.cluster().explosiveId()) == null) {
                logger.severe("[AirSupport] strikes." + strike.id() + ".cluster.explosive_id '" + strike.cluster().explosiveId()
                        + "' is not an enabled explosive in explosive/explosive.yml. This strike will be rejected until it is configured.");
            }
        }
    }

    // ---------------------------------------------------------------- radios

    /** @return the usable radio this item is, or null. */
    public AirSupportSettings.Radio identifyRadio(ItemStack item) {
        AirSupportSettings current = settings;

        if (!current.enabled() || item == null || item.getType().isAir()) return null;

        for (AirSupportSettings.Radio radio : current.radios().values()) {
            if (!current.radioUsable(radio)) continue;

            try {
                if (itemResolver.matches(item, radio.itemId())) return radio;
            } catch (RuntimeException exception) {
                // An item that cannot be resolved is simply not this radio.
            }
        }

        return null;
    }

    public int cooldownRemaining(UUID playerId, AirSupportSettings.Radio radio) {
        return cooldowns.remainingSeconds(playerId, radio.id());
    }

    /** Shows the cooldown of the radio each player is holding. Called about once per second. */
    public void updateCooldownDisplay() {
        AirSupportSettings current = settings;

        if (!current.enabled() || !current.cooldownDisplay().enabled()) return;

        for (Player player : server.getOnlinePlayers()) {
            AirSupportSettings.Radio radio = identifyRadio(player.getInventory().getItemInMainHand());
            if (radio == null) continue;

            int remaining = cooldowns.remainingSeconds(player.getUniqueId(), radio.id());
            String template = remaining > 0 ? current.cooldownDisplay().cooling() : current.cooldownDisplay().ready();
            String text = template.replace("{name}", radio.displayName()).replace("{time}", formatTime(remaining));

            player.sendActionBar(LegacyComponentSerializer.legacyAmpersand().deserialize(text));
        }
    }

    // ---------------------------------------------------------------- requests

    public TargetValidator.Result previewTarget(AirSupportSettings.Radio radio, World world, int x, int y, int z) {
        AirSupportSettings current = settings;

        if (radio.type() == AirSupportType.SUPPLY_DROP) return previewSupply(world, x, y, z);

        AirSupportSettings.Strike strike = current.strikes().get(radio.targetId());
        if (strike == null) return TargetValidator.Result.fail("Air strikes are not available.");

        String forbidden = restrictionChecker.check(current.restrictions(), AirSupportType.AIR_STRIKE, world, x, z, strike.footprintRadius());
        if (forbidden != null) return TargetValidator.Result.fail(forbidden);

        return validator.validateBomb(world, x, y, z, current.maxCoordinate(), strike.spawnHeight());
    }

    public TargetValidator.Result previewSupply(World world, int x, int y, int z) {
        AirSupportSettings current = settings;

        if (current.supply() == null) return TargetValidator.Result.fail("Supply drops are not available.");

        String forbidden = restrictionChecker.check(current.restrictions(), AirSupportType.SUPPLY_DROP, world, x, z, 0.0);
        if (forbidden != null) return TargetValidator.Result.fail(forbidden);

        return validator.validateSupply(world, x, y, z, current.maxCoordinate(), current.supply().fallHeight());
    }

    public AirSupportRequestResult requestManual(UUID ownerId, String radioId, UUID worldId, int x, int y, int z) {
        Objects.requireNonNull(ownerId, "ownerId");

        AirSupportSettings current = settings;
        World world = server.getWorld(worldId);

        if (world == null) return AirSupportRequestResult.rejected("The target world is not available.");
        if (!current.enabled()) return AirSupportRequestResult.rejected("AirSupport is disabled.");

        AirSupportSettings.Radio radio = current.radio(radioId);

        if (radio == null || !current.radioUsable(radio)) return AirSupportRequestResult.rejected("This radio is disabled.");

        AirSupportType type = radio.type();

        if (type == AirSupportType.SUPPLY_DROP) {
            SupplyDropDefinition definition = definitions.get(radio.targetId());

            if (definition == null || !definition.isEnabled() || !definition.manual() || !lootService.hasValidEntries(definition)) {
                return AirSupportRequestResult.rejected("Supply drops are currently unavailable. Contact an administrator.");
            }
        } else if (!strikeReady(current.strikes().get(radio.targetId()))) {
            return AirSupportRequestResult.rejected(radio.displayName() + " is not configured. Contact an administrator.");
        }

        int remaining = cooldowns.remainingSeconds(ownerId, radio.id());
        if (remaining > 0) return AirSupportRequestResult.rejected("The radio is on cooldown: " + remaining + "s remaining.");

        if (active.activeCount() >= current.maxActiveOperations()) {
            return AirSupportRequestResult.rejected("Too many air support operations are active. Try again shortly.");
        }

        TargetValidator.Result validation = previewTarget(radio, world, x, y, z);
        if (!validation.valid()) return AirSupportRequestResult.rejected(validation.reason());

        // Everything checked: the request is accepted, so the cooldown starts now.
        cooldowns.start(ownerId, radio.id(), radio.cooldownSeconds());
        accept(type, ownerId, world, x, y, z, radio.targetId(), radio.displayName(), headingFor(ownerId, x, z), current);

        return AirSupportRequestResult.accepted(type == AirSupportType.SUPPLY_DROP
                ? "Supply drop confirmed. Delivery in " + seconds(current.warningTicks()) + "s."
                : "Air strike confirmed. Impact in " + seconds(current.warningTicks()) + "s.");
    }

    /** Automatic drops use no radio, no player and no cooldown. */
    public boolean acceptAuto(World world, SupplyDropDefinition definition, int x, int y, int z) {
        AirSupportSettings current = settings;

        if (active.activeCount() >= current.maxActiveOperations()) return false;
        if (!previewSupply(world, x, y, z).valid()) return false;

        accept(AirSupportType.SUPPLY_DROP, null, world, x, y, z, definition.id(), definition.displayName(), 0.0, current);
        return true;
    }

    public SupplyDropDefinition pickAutoDefinition() {
        List<SupplyDropDefinition> eligible = new ArrayList<>();

        for (SupplyDropDefinition definition : definitions.values()) {
            if (definition.isEnabled() && definition.auto() && lootService.hasValidEntries(definition)) eligible.add(definition);
        }

        if (eligible.isEmpty()) return null;

        return eligible.get(ThreadLocalRandom.current().nextInt(eligible.size()));
    }

    public int activeCount() {
        return active.activeCount();
    }

    private void accept(AirSupportType type, UUID ownerId, World world, int x, int y, int z, String targetId, String name, double heading, AirSupportSettings current) {
        tickets.acquire(world, x >> 4, z >> 4);

        PendingAirSupport pending = new PendingAirSupport(type, ownerId, world.getUID(), x, y, z, targetId, heading, current.warningTicks());
        active.addPending(pending);

        String template = type == AirSupportType.SUPPLY_DROP ? current.messages().supplyWarning() : current.messages().strikeWarning();
        String message = ChatColor.translateAlternateColorCodes('&', template
                .replace("{name}", name)
                .replace("{x}", String.valueOf(x))
                .replace("{y}", String.valueOf(y))
                .replace("{z}", String.valueOf(z))
                .replace("{seconds}", String.valueOf(seconds(current.warningTicks()))));

        for (Player player : world.getPlayers()) player.sendMessage(message);
    }

    /** Direction the strike travels in: from the radio user towards the target, or where they look when too close. */
    private double headingFor(UUID ownerId, int x, int z) {
        Player owner = server.getPlayer(ownerId);
        if (owner == null) return 0.0;

        Location location = owner.getLocation();
        double dx = x + 0.5 - location.getX();
        double dz = z + 0.5 - location.getZ();

        if (dx * dx + dz * dz < 4.0) {
            double yaw = Math.toRadians(location.getYaw());
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
        }

        return Math.atan2(dz, dx);
    }

    // ---------------------------------------------------------------- tick

    public void tick(int elapsedTicks) {
        if (!active.pending().isEmpty()) {
            for (PendingAirSupport pending : List.copyOf(active.pending())) {
                if (pending.advance(elapsedTicks)) fire(pending);
            }
        }

        if (!active.drops().isEmpty()) {
            for (SupplyDropRuntime drop : List.copyOf(active.drops())) {
                if (drop.isFalling()) supplyProcessor.tickFalling(drop, elapsedTicks);
                else if (!drop.isRemoved()) chestManager.tick(drop, elapsedTicks);
            }
        }

        if (!active.strikes().isEmpty()) {
            for (StrikeOperation strike : List.copyOf(active.strikes())) {
                if (strikeProcessor.tick(strike, elapsedTicks)) continue;

                // The target chunk ticket taken on acceptance is held until the last bomb is gone.
                tickets.release(strike.getWorldId(), strike.getTargetX() >> 4, strike.getTargetZ() >> 4);
                active.removeStrike(strike.getId());
            }
        }
    }

    private void fire(PendingAirSupport pending) {
        active.removePending(pending.getId());

        AirSupportSettings current = settings;
        World world = server.getWorld(pending.getWorldId());
        int chunkX = pending.getX() >> 4;
        int chunkZ = pending.getZ() >> 4;

        if (world == null) {
            tickets.release(pending.getWorldId(), chunkX, chunkZ);
            cancelNotice(pending, "the target world is no longer available.");
            return;
        }

        try {
            if (pending.getType() == AirSupportType.SUPPLY_DROP) {
                SupplyDropDefinition definition = definitions.get(pending.getTargetId());

                // Final safety check: the target may have changed during the warning.
                TargetValidator.Result validation = previewSupply(world, pending.getX(), pending.getY(), pending.getZ());

                if (!validation.valid()) {
                    tickets.release(pending.getWorldId(), chunkX, chunkZ);
                    cancelNotice(pending, validation.reason());
                    return;
                }

                if (definition == null || !definition.isEnabled() || !lootService.hasValidEntries(definition) || current.supply() == null) {
                    tickets.release(pending.getWorldId(), chunkX, chunkZ);
                    cancelNotice(pending, "the supply drop is no longer available.");
                    return;
                }

                // The chunk ticket taken on acceptance now belongs to the drop.
                active.addDrop(supplyProcessor.spawn(world, pending.getX(), pending.getY(), pending.getZ(), definition, current));
                return;
            }

            AirSupportSettings.Strike strike = current.strikes().get(pending.getTargetId());

            if (!strikeReady(strike)) {
                tickets.release(pending.getWorldId(), chunkX, chunkZ);
                cancelNotice(pending, "the air strike is no longer available.");
                return;
            }

            String forbidden = restrictionChecker.check(current.restrictions(), AirSupportType.AIR_STRIKE, world, pending.getX(), pending.getZ(), strike.footprintRadius());
            TargetValidator.Result validation = forbidden == null
                    ? validator.validateBomb(world, pending.getX(), pending.getY(), pending.getZ(), current.maxCoordinate(), strike.spawnHeight())
                    : TargetValidator.Result.fail(forbidden);

            if (!validation.valid()) {
                tickets.release(pending.getWorldId(), chunkX, chunkZ);
                cancelNotice(pending, validation.reason());
                return;
            }

            // The target chunk ticket now belongs to the strike and is released when its last bomb is gone.
            strikeProcessor.start(world, pending.getOwnerId(), strike, pending.getX(), pending.getY(), pending.getZ(), pending.getHeadingRadians());
        } catch (RuntimeException exception) {
            tickets.release(pending.getWorldId(), chunkX, chunkZ);
            logger.log(Level.SEVERE, "[AirSupport] Failed to create " + pending.getType() + " payload at "
                    + pending.getX() + ", " + pending.getY() + ", " + pending.getZ(), exception);
            cancelNotice(pending, "the payload could not be created.");
        }
    }

    private void cancelNotice(PendingAirSupport pending, String reason) {
        logger.warning("[AirSupport] " + pending.getType() + " at " + pending.getX() + ", " + pending.getY() + ", " + pending.getZ() + " cancelled: " + reason);

        if (pending.getOwnerId() == null) return;

        Player owner = server.getPlayer(pending.getOwnerId());
        if (owner != null) owner.sendMessage(ChatColor.RED + "Your air support request was cancelled: " + reason);
    }

    // ---------------------------------------------------------------- admin

    public List<String> describeActive() {
        List<String> lines = new ArrayList<>();

        for (PendingAirSupport pending : active.pending()) {
            lines.add("warning " + shortId(pending.getId()) + " " + pending.getType() + " '" + pending.getTargetId() + "' at "
                    + pending.getX() + ", " + pending.getY() + ", " + pending.getZ() + " in " + seconds(pending.getRemainingTicks()) + "s");
        }

        for (SupplyDropRuntime drop : active.drops()) {
            lines.add("drop " + shortId(drop.getId()) + " " + drop.getState() + " '" + drop.getDefinition().id() + "' at "
                    + drop.getX() + ", " + drop.getLandingY() + ", " + drop.getZ());
        }

        for (StrikeOperation strike : active.strikes()) {
            lines.add("strike " + shortId(strike.getId()) + " '" + strike.getStrike().id() + "' at " + strike.getTargetX() + ", "
                    + strike.getTargetY() + ", " + strike.getTargetZ() + " (" + strike.getBombIds().size() + " bomb(s) in flight)");
        }

        return lines;
    }

    public List<String> dropIdPrefixes() {
        return active.drops().stream().map(drop -> shortId(drop.getId())).toList();
    }

    /** @return the number of drops removed: 0 for no match, -1 when the prefix is ambiguous. */
    public int removeDrop(String idPrefix) {
        List<SupplyDropRuntime> matches = active.drops().stream()
                .filter(drop -> drop.getId().toString().startsWith(idPrefix.toLowerCase()))
                .toList();

        if (matches.size() > 1) return -1;
        if (matches.isEmpty()) return 0;

        chestManager.remove(matches.get(0));
        return 1;
    }

    public int removeAllDrops() {
        List<SupplyDropRuntime> all = List.copyOf(active.drops());
        for (SupplyDropRuntime drop : all) chestManager.remove(drop);
        return all.size();
    }

    // ---------------------------------------------------------------- lifecycle

    /** Releases everything this module owns. Landed chests stay in the world as ordinary chests. */
    public void shutdown() {
        for (SupplyDropRuntime drop : List.copyOf(active.drops())) {
            if (!drop.isFalling()) continue;

            World world = server.getWorld(drop.getWorldId());
            if (world == null) continue;

            for (UUID visualId : drop.getVisualEntityIds()) {
                var visual = world.getEntity(visualId);
                if (visual != null) visual.remove();
            }
        }

        // Bombs already handed to the Explosive module are cancelled/removed by that module's own shutdown.
        tickets.releaseAll();
        active.clear();
        cooldowns.clear();
    }

    private boolean strikeReady(AirSupportSettings.Strike strike) {
        if (strike == null || explosiveTemplate(strike.explosiveId()) == null) return false;

        return strike.cluster() == null || explosiveTemplate(strike.cluster().explosiveId()) != null;
    }

    private ExplosiveTemplate explosiveTemplate(String explosiveId) {
        ExplosiveTemplate template = explosiveRegistry.get(explosiveId);
        return template != null && template.isEnabled() ? template : null;
    }

    private String formatTime(int totalSeconds) {
        return (totalSeconds / 60) + ":" + String.format("%02d", totalSeconds % 60);
    }

    private int seconds(int ticks) {
        return (int) Math.ceil(ticks / (double) TICKS_PER_SECOND);
    }

    private String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }
}
