package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.BombOperation;
import me.model.arsenalWorkshop.airsupport.runtime.PendingAirSupport;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import me.model.arsenalWorkshop.airsupport.strike.PrecisionBombProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyChestManager;
import me.model.arsenalWorkshop.airsupport.supply.SupplyDropProcessor;
import me.model.arsenalWorkshop.airsupport.supply.SupplyLootService;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.registry.SupplyDropRegistry;
import org.bukkit.ChatColor;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point of the AirSupport module: accepts requests, runs the warning countdown and hands payloads
 * to the supply drop / precision bomb processors. All state is touched from the main thread only.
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
    private final SupplyLootService lootService;
    private final SupplyDropProcessor supplyProcessor;
    private final SupplyChestManager chestManager;
    private final PrecisionBombProcessor bombProcessor;
    private final ExplosiveRegistry explosiveRegistry;

    private volatile AirSupportSettings settings;

    public AirSupportService(
            Server server,
            Logger logger,
            SupplyDropRegistry definitions,
            ActiveAirSupportRegistry active,
            RadioCooldownTracker cooldowns,
            ChunkTicketManager tickets,
            TargetValidator validator,
            SupplyLootService lootService,
            SupplyDropProcessor supplyProcessor,
            SupplyChestManager chestManager,
            PrecisionBombProcessor bombProcessor,
            ExplosiveRegistry explosiveRegistry,
            AirSupportSettings settings
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.definitions = Objects.requireNonNull(definitions, "definitions");
        this.active = Objects.requireNonNull(active, "active");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
        this.tickets = Objects.requireNonNull(tickets, "tickets");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.lootService = Objects.requireNonNull(lootService, "lootService");
        this.supplyProcessor = Objects.requireNonNull(supplyProcessor, "supplyProcessor");
        this.chestManager = Objects.requireNonNull(chestManager, "chestManager");
        this.bombProcessor = Objects.requireNonNull(bombProcessor, "bombProcessor");
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public AirSupportSettings getSettings() {
        return settings;
    }

    public void applySettings(AirSupportSettingsParser.Result parsed) {
        definitions.clear();
        for (SupplyDropDefinition definition : parsed.definitions()) definitions.register(definition);

        settings = parsed.settings();

        AirSupportSettings.PrecisionBomb bomb = settings.bomb();

        if (settings.enabled() && settings.strikeRadio() != null && bomb != null && explosiveTemplate(bomb.explosiveId()) == null) {
            logger.severe("[AirSupport] precision_bomb.explosive_id '" + bomb.explosiveId()
                    + "' is not an enabled explosive in explosive.yml. Air Strike requests will be rejected until it is configured.");
        }
    }

    // ---------------------------------------------------------------- requests

    public TargetValidator.Result previewTarget(AirSupportType type, World world, int x, int y, int z) {
        AirSupportSettings current = settings;

        return switch (type) {
            case SUPPLY_DROP -> current.supply() == null
                    ? TargetValidator.Result.fail("Supply drops are not available.")
                    : validator.validateSupply(world, x, y, z, current.maxCoordinate(), current.supply().fallHeight());
            case AIR_STRIKE -> current.bomb() == null
                    ? TargetValidator.Result.fail("Air strikes are not available.")
                    : validator.validateBomb(world, x, y, z, current.maxCoordinate(), current.bomb().spawnHeight());
        };
    }

    public int cooldownRemaining(UUID playerId, AirSupportType type) {
        return cooldowns.remainingSeconds(playerId, type);
    }

    public AirSupportRequestResult requestManual(UUID ownerId, AirSupportType type, UUID worldId, int x, int y, int z) {
        Objects.requireNonNull(ownerId, "ownerId");

        AirSupportSettings current = settings;
        World world = server.getWorld(worldId);

        if (world == null) return AirSupportRequestResult.rejected("The target world is not available.");
        if (!current.enabled()) return AirSupportRequestResult.rejected("AirSupport is disabled.");

        boolean radioEnabled = type == AirSupportType.SUPPLY_DROP ? current.supplyRadioEnabled() : current.strikeRadioEnabled();
        if (!radioEnabled) return AirSupportRequestResult.rejected("This radio is disabled.");

        AirSupportSettings.Radio radio = type == AirSupportType.SUPPLY_DROP ? current.supplyRadio() : current.strikeRadio();
        String definitionId = null;

        if (type == AirSupportType.SUPPLY_DROP) {
            SupplyDropDefinition definition = definitions.get(radio.definitionId());

            if (definition == null || !definition.isEnabled() || !definition.manual() || !lootService.hasValidEntries(definition)) {
                return AirSupportRequestResult.rejected("Supply drops are currently unavailable. Contact an administrator.");
            }

            definitionId = definition.id();
        } else if (explosiveTemplate(current.bomb().explosiveId()) == null) {
            return AirSupportRequestResult.rejected("Precision Bomb is not configured. Contact an administrator.");
        }

        int remaining = cooldowns.remainingSeconds(ownerId, type);
        if (remaining > 0) return AirSupportRequestResult.rejected("The radio is on cooldown: " + remaining + "s remaining.");

        if (active.activeCount() >= current.maxActiveOperations()) {
            return AirSupportRequestResult.rejected("Too many air support operations are active. Try again shortly.");
        }

        TargetValidator.Result validation = previewTarget(type, world, x, y, z);
        if (!validation.valid()) return AirSupportRequestResult.rejected(validation.reason());

        // Everything checked: the request is accepted, so the cooldown starts now.
        cooldowns.start(ownerId, type, radio.cooldownSeconds());
        accept(type, ownerId, world, x, y, z, definitionId, current);

        return AirSupportRequestResult.accepted(type == AirSupportType.SUPPLY_DROP
                ? "Supply drop confirmed. Delivery in " + seconds(current.warningTicks()) + "s."
                : "Air strike confirmed. Impact in " + seconds(current.warningTicks()) + "s.");
    }

    /** Automatic drops use no radio, no player and no cooldown. */
    public boolean acceptAuto(World world, SupplyDropDefinition definition, int x, int y, int z) {
        AirSupportSettings current = settings;

        if (active.activeCount() >= current.maxActiveOperations()) return false;
        if (!previewTarget(AirSupportType.SUPPLY_DROP, world, x, y, z).valid()) return false;

        accept(AirSupportType.SUPPLY_DROP, null, world, x, y, z, definition.id(), current);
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

    private void accept(AirSupportType type, UUID ownerId, World world, int x, int y, int z, String definitionId, AirSupportSettings current) {
        tickets.acquire(world, x >> 4, z >> 4);

        PendingAirSupport pending = new PendingAirSupport(type, ownerId, world.getUID(), x, y, z, definitionId, current.warningTicks());
        active.addPending(pending);

        String template = type == AirSupportType.SUPPLY_DROP ? current.messages().supplyWarning() : current.messages().strikeWarning();
        String message = ChatColor.translateAlternateColorCodes('&', template
                .replace("{x}", String.valueOf(x))
                .replace("{y}", String.valueOf(y))
                .replace("{z}", String.valueOf(z))
                .replace("{seconds}", String.valueOf(seconds(current.warningTicks()))));

        for (Player player : world.getPlayers()) player.sendMessage(message);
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

        if (!active.bombs().isEmpty()) {
            for (BombOperation bomb : List.copyOf(active.bombs())) {
                if (bombProcessor.tick(bomb, elapsedTicks)) continue;

                tickets.release(bomb.getWorldId(), bomb.getChunkX(), bomb.getChunkZ());
                active.removeBomb(bomb.getExplosiveRuntimeId());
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

        // Final safety check: the target may have changed during the warning.
        TargetValidator.Result validation = previewTarget(pending.getType(), world, pending.getX(), pending.getY(), pending.getZ());

        if (!validation.valid()) {
            tickets.release(pending.getWorldId(), chunkX, chunkZ);
            cancelNotice(pending, validation.reason());
            return;
        }

        try {
            if (pending.getType() == AirSupportType.SUPPLY_DROP) {
                SupplyDropDefinition definition = definitions.get(pending.getDefinitionId());

                if (definition == null || !definition.isEnabled() || !lootService.hasValidEntries(definition) || current.supply() == null) {
                    tickets.release(pending.getWorldId(), chunkX, chunkZ);
                    cancelNotice(pending, "the supply drop is no longer available.");
                    return;
                }

                // The chunk ticket taken on acceptance now belongs to the drop.
                active.addDrop(supplyProcessor.spawn(world, pending.getX(), pending.getY(), pending.getZ(), definition, current));
                return;
            }

            if (current.bomb() == null) {
                tickets.release(pending.getWorldId(), chunkX, chunkZ);
                cancelNotice(pending, "air strikes are no longer available.");
                return;
            }

            // The chunk ticket now belongs to the bomb operation and is released when the explosive finishes.
            bombProcessor.launch(world, pending.getOwnerId(), pending.getX(), pending.getY(), pending.getZ(), current);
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
            lines.add("warning " + shortId(pending.getId()) + " " + pending.getType() + " at " + pending.getX() + ", " + pending.getY() + ", " + pending.getZ()
                    + " in " + seconds(pending.getRemainingTicks()) + "s");
        }

        for (SupplyDropRuntime drop : active.drops()) {
            lines.add("drop " + shortId(drop.getId()) + " " + drop.getState() + " '" + drop.getDefinition().id() + "' at "
                    + drop.getX() + ", " + drop.getLandingY() + ", " + drop.getZ());
        }

        for (BombOperation bomb : active.bombs()) lines.add("bomb " + shortId(bomb.getExplosiveRuntimeId()));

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

            var visual = world.getEntity(drop.getVisualEntityId());
            if (visual != null) visual.remove();
        }

        tickets.releaseAll();
        active.clear();
        cooldowns.clear();
    }

    private ExplosiveTemplate explosiveTemplate(String explosiveId) {
        ExplosiveTemplate template = explosiveRegistry.get(explosiveId);
        return template != null && template.isEnabled() ? template : null;
    }

    private int seconds(int ticks) {
        return (int) Math.ceil(ticks / (double) TICKS_PER_SECOND);
    }

    private String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }
}
