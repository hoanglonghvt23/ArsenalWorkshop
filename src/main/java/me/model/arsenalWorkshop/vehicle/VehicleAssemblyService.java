package me.model.arsenalWorkshop.vehicle;

import me.model.arsenalWorkshop.hud.ProgressBar;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.repair.RepairService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Building a vehicle in the world. With a vehicle repair kit in one hand and a part in the other, a right click
 * places the first part (a "frame") on the ground, then adds the next ones to it; the last part turns the frame
 * into a real vehicle. A tank is built from hull, turret and gun, a helicopter from body, rotor and tail rotor. A part and one kit use are only taken when the timed installation finishes, so cancelling,
 * quitting or a crash never loses anything.
 *
 * <p>A frame is a persistent {@link Interaction} entity that keeps the vehicle id, stage, health and heading in its
 * persistent data; the model displays are not persistent and are rebuilt on load. One timer runs only while
 * somebody is installing a part.
 */
public final class VehicleAssemblyService {
    private static final long TICK_PERIOD = 2L;
    private static final double REACH = 6.0;
    /** Longer than {@link #REACH}: the builder has to stand outside the new vehicle. */
    private static final double PLACE_REACH = 8.0;
    /** One click can arrive both as an entity click and as an item use. */
    private static final long CLICK_GAP_MILLIS = 250L;
    private static final double MAX_MOVE = 0.5;
    /** Share of the footprint that needs a solid block under it. */
    private static final double MIN_GROUND = 0.8;
    private static final float DROP_HEIGHT = 2.0f;
    private static final int DROP_TICKS = 6;
    private record Blueprint(List<String> names, List<String> items, List<Integer> ticks) {
    }

    /** The parts a vehicle is built from, in order. */
    private static List<String> partNames(VehicleTemplate template) {
        if (template.helicopter() != null) {
            return template.helicopter().tailRotor() == null ? List.of("body", "rotor") : List.of("body", "rotor", "tail_rotor");
        }
        if (template.turret() != null && template.gun() != null) return List.of("hull", "turret", "gun");
        return null;
    }

    private static final class Frame {
        final String templateId;
        final float yaw;
        final List<UUID> displays = new ArrayList<>();
        /** Parts installed: 1 = hull, 2 = hull and turret. */
        int stage;
        double health;

        Frame(String templateId, float yaw, int stage) {
            this.templateId = templateId;
            this.yaw = yaw;
            this.stage = stage;
        }
    }

    private static final class Session {
        /** The frame being worked on, or null while placing a new hull at {@link #spot}. */
        UUID frameId;
        Location spot;
        String templateId;
        int part;
        EquipmentSlot partHand;
        Location start;
        int totalTicks;
        int elapsed;
    }

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver itemResolver;
    private final VehicleService vehicleService;
    private final RepairService repairService;
    private final NamespacedKey templateKey;
    private final NamespacedKey stageKey;
    private final NamespacedKey yawKey;
    private final NamespacedKey healthKey;
    private final double healthRatio;
    private final double dropChance;
    private final Map<String, Blueprint> blueprints = new LinkedHashMap<>();
    private final Map<UUID, Frame> frames = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private BukkitTask task;
    private final Map<UUID, Long> lastClick = new HashMap<>();

    public VehicleAssemblyService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver itemResolver,
                                  VehicleService vehicleService, RepairService repairService, FileConfiguration configuration) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.vehicleService = Objects.requireNonNull(vehicleService, "vehicleService");
        this.repairService = Objects.requireNonNull(repairService, "repairService");
        this.templateKey = new NamespacedKey(plugin, "frame_vehicle");
        this.stageKey = new NamespacedKey(plugin, "frame_stage");
        this.yawKey = new NamespacedKey(plugin, "frame_yaw");
        this.healthKey = new NamespacedKey(plugin, "frame_health");
        this.healthRatio = Math.max(0.01, configuration.getDouble("frame.health_ratio", 0.5));
        this.dropChance = Math.max(0.0, Math.min(1.0, configuration.getDouble("frame.drop_chance", 0.5)));
        loadBlueprints(configuration);
    }

    /** Like the vehicles themselves, a bad entry is skipped with a warning instead of stopping the plugin. */
    private void loadBlueprints(FileConfiguration configuration) {
        ConfigurationSection vehicles = configuration.getConfigurationSection("vehicles");
        if (vehicles == null) return;

        for (String id : vehicles.getKeys(false)) {
            VehicleTemplate template = vehicleService.template(id);
            List<String> names = template == null ? null : partNames(template);
            if (names == null) {
                plugin.getLogger().warning("gameplay/assembly.yml: '" + id + "' skipped, it is not a loaded vehicle with a turret and a gun, or a helicopter.");
                continue;
            }

            List<String> items = new ArrayList<>();
            List<Integer> ticks = new ArrayList<>();
            for (String part : names) {
                String item = vehicles.getString(id + "." + part + ".item");
                if (item == null || !itemResolver.exists(item)) break;
                items.add(item);
                ticks.add((int) Math.max(20, Math.round(vehicles.getDouble(id + "." + part + ".seconds", 10.0) * 20.0)));
            }
            if (items.size() < names.size()) {
                plugin.getLogger().warning("gameplay/assembly.yml: '" + id + "' skipped, a part item is missing or does not exist.");
                continue;
            }
            blueprints.put(id, new Blueprint(names, items, ticks));
        }
    }

    /** The box around a vehicle's hitboxes, in world coordinates. */
    static BoundingBox footprint(VehicleTemplate template, Location origin, double yaw) {
        BoundingBox result = null;
        for (BoundingBox box : template.durability().hitboxes()) {
            for (double x : new double[]{box.getMinX(), box.getMaxX()}) {
                for (double z : new double[]{box.getMinZ(), box.getMaxZ()}) {
                    // Vehicle frame (x right, z forward) to world axes.
                    Vector3f corner = new Vector3f((float) -x, 0.0f, (float) z).rotateY((float) Math.toRadians(-yaw));
                    BoundingBox edge = BoundingBox.of(
                            new Vector(origin.getX() + corner.x, origin.getY() + box.getMinY(), origin.getZ() + corner.z),
                            new Vector(origin.getX() + corner.x, origin.getY() + box.getMaxY(), origin.getZ() + corner.z));
                    if (result == null) result = edge;
                    else result.union(edge);
                }
            }
        }
        return result;
    }

    public boolean isFrame(Entity entity) {
        return frames.containsKey(entity.getUniqueId());
    }

    public boolean isInstalling(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    // ---------------------------------------------------------------- clicks

    /**
     * A right click that may belong to assembly.
     *
     * @return true if it did (the caller cancels the event)
     */
    public boolean use(Player player) {
        if (isInstalling(player)) return true;
        if (player.getGameMode() == GameMode.SPECTATOR || player.isInsideVehicle() || repairService.isRepairing(player)) return false;

        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        EquipmentSlot partHand = null;
        if (repairService.isVehicleKit(main) && isPart(off)) partHand = EquipmentSlot.OFF_HAND;
        else if (repairService.isVehicleKit(off) && isPart(main)) partHand = EquipmentSlot.HAND;

        // Anything else in the main hand (a gun, food) keeps working next to a frame.
        if (partHand == null && !main.getType().isAir()) return false;

        UUID frameId = targetFrame(player);
        if (partHand == null && frameId == null) return false;

        long now = System.currentTimeMillis();
        Long previous = lastClick.put(player.getUniqueId(), now);
        if (previous != null && now - previous < CLICK_GAP_MILLIS) return true;

        if (partHand == null) {
            if (player.isSneaking()) dismantle(player, frameId);
            else describe(player, frameId);
            return true;
        }

        ItemStack part = player.getInventory().getItem(partHand);
        if (frameId != null) install(player, frameId, part, partHand);
        else place(player, part, partHand);
        return true;
    }

    private boolean isPart(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        return blueprints.values().stream().anyMatch(blueprint -> blueprint.items().stream().anyMatch(id -> itemResolver.matches(item, id)));
    }

    private UUID targetFrame(Player player) {
        if (frames.isEmpty()) return null;

        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult wall = player.getWorld().rayTraceBlocks(eye, direction, REACH, FluidCollisionMode.NEVER, true);
        double best = wall == null ? REACH : wall.getHitPosition().distance(eye.toVector());
        UUID found = null;

        for (Map.Entry<UUID, Frame> entry : frames.entrySet()) {
            Entity anchor = plugin.getServer().getEntity(entry.getKey());
            if (anchor == null || !anchor.getWorld().equals(player.getWorld())) continue;

            BoundingBox box = frameBox(anchor, entry.getValue());
            if (box.contains(eye.toVector())) return entry.getKey();

            RayTraceResult hit = box.rayTrace(eye.toVector(), direction, best);
            if (hit == null) continue;
            best = hit.getHitPosition().distance(eye.toVector());
            found = entry.getKey();
        }
        return found;
    }

    private BoundingBox frameBox(Entity anchor, Frame frame) {
        return footprint(vehicleService.template(frame.templateId), anchor.getLocation(), frame.yaw);
    }

    private void place(Player player, ItemStack part, EquipmentSlot partHand) {
        String templateId = null;
        for (Map.Entry<String, Blueprint> entry : blueprints.entrySet()) {
            if (itemResolver.matches(part, entry.getValue().items().get(0))) templateId = entry.getKey();
        }
        if (templateId == null) {
            tell(player, "Place a hull first, then look at it to add this part.", NamedTextColor.RED);
            return;
        }

        RayTraceResult ground = player.rayTraceBlocks(PLACE_REACH, FluidCollisionMode.NEVER);
        if (ground == null || ground.getHitBlock() == null || ground.getHitBlockFace() != BlockFace.UP) {
            tell(player, "Look at the ground where the vehicle should stand.", NamedTextColor.RED);
            return;
        }

        float yaw = Math.round((player.getLocation().getYaw() + 180.0f) / 90.0f) * 90.0f; // front towards the builder
        Location spot = new Location(player.getWorld(), ground.getHitBlock().getX() + 0.5,
                ground.getHitPosition().getY(), ground.getHitBlock().getZ() + 0.5, yaw, 0.0f);
        if (!checkSpace(player, vehicleService.template(templateId), spot, yaw, null)) return;

        Session session = new Session();
        session.spot = spot;
        session.templateId = templateId;
        session.part = 0;
        begin(player, session, partHand);
    }

    private void install(Player player, UUID frameId, ItemStack part, EquipmentSlot partHand) {
        Frame frame = frames.get(frameId);
        Entity anchor = plugin.getServer().getEntity(frameId);
        if (anchor == null) return;

        if (!itemResolver.matches(part, blueprints.get(frame.templateId).items().get(frame.stage))) {
            tell(player, "This frame needs a " + partLabel(frame.templateId, frame.stage) + ".", NamedTextColor.RED);
            return;
        }
        if (sessions.values().stream().anyMatch(other -> frameId.equals(other.frameId))) {
            tell(player, "Somebody is already working on this frame.", NamedTextColor.RED);
            return;
        }
        // The last part makes the real vehicle, so the space must still be free.
        if (frame.stage == lastStage(frame.templateId)
                && !checkSpace(player, vehicleService.template(frame.templateId), anchor.getLocation(), frame.yaw, frame)) return;

        Session session = new Session();
        session.frameId = frameId;
        session.templateId = frame.templateId;
        session.part = frame.stage;
        begin(player, session, partHand);
    }

    /** Solid ground under the vehicle and nothing in its way; draws the outline (red when it does not fit). */
    private boolean checkSpace(Player player, VehicleTemplate template, Location spot, float yaw, Frame self) {
        World world = spot.getWorld();
        BoundingBox area = footprint(template, spot, yaw);
        // Shrunk a little so that blocks only touching the box do not count.
        BoundingBox inner = area.clone().expand(-0.05);

        if (!mayBuild(player, area)) {
            outline(player, area, Color.RED);
            tell(player, "You are not allowed to place a vehicle on this land.", NamedTextColor.RED);
            return false;
        }

        boolean clear = true;
        int ground = 0;
        int columns = 0;
        for (int x = floor(inner.getMinX()); x <= floor(inner.getMaxX()) && clear; x++) {
            for (int z = floor(inner.getMinZ()); z <= floor(inner.getMaxZ()) && clear; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    clear = false;
                    break;
                }
                columns++;
                if (!world.getBlockAt(x, floor(spot.getY() - 0.1), z).isPassable()) ground++;
                for (int y = floor(inner.getMinY()); y <= floor(inner.getMaxY()); y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (!block.isPassable() || block.isLiquid()) {
                        clear = false;
                        break;
                    }
                }
            }
        }

        clear = clear
                && world.getNearbyEntities(inner, entity -> entity instanceof LivingEntity
                        && !(entity instanceof Player other && other.getGameMode() == GameMode.SPECTATOR)).isEmpty()
                && !vehicleService.overlaps(world, inner)
                && !overlapsFrame(world, inner, self);

        boolean supported = columns > 0 && ground >= columns * MIN_GROUND;
        outline(player, area, clear && supported ? Color.LIME : Color.RED);
        if (!clear) tell(player, "Not enough room for the vehicle here (stand outside the outline).", NamedTextColor.RED);
        else if (!supported) tell(player, "The ground here is not solid and flat enough.", NamedTextColor.RED);
        return clear && supported;
    }

    /** Every column the vehicle covers, at the bottom and the top, so it cannot reach into protected land. */
    private boolean mayBuild(Player player, BoundingBox area) {
        BoundingBox inner = area.clone().expand(-0.05);
        for (int x = floor(inner.getMinX()); x <= floor(inner.getMaxX()); x++) {
            for (int z = floor(inner.getMinZ()); z <= floor(inner.getMaxZ()); z++) {
                if (!BuildProtection.canBuild(player, new Location(player.getWorld(), x, floor(inner.getMinY()), z))
                        || !BuildProtection.canBuild(player, new Location(player.getWorld(), x, floor(inner.getMaxY()), z))) return false;
            }
        }
        return true;
    }

    private boolean overlapsFrame(World world, BoundingBox area, Frame self) {
        for (Map.Entry<UUID, Frame> entry : frames.entrySet()) {
            Entity anchor = plugin.getServer().getEntity(entry.getKey());
            if (entry.getValue() == self || anchor == null || !anchor.getWorld().equals(world)) continue;
            if (frameBox(anchor, entry.getValue()).overlaps(area)) return true;
        }
        return false;
    }

    private void outline(Player player, BoundingBox box, Color color) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.2f);
        double y = box.getMinY() + 0.1;
        for (double x = box.getMinX(); x <= box.getMaxX(); x += 0.5) {
            player.spawnParticle(Particle.DUST, x, y, box.getMinZ(), 1, dust);
            player.spawnParticle(Particle.DUST, x, y, box.getMaxZ(), 1, dust);
        }
        for (double z = box.getMinZ(); z <= box.getMaxZ(); z += 0.5) {
            player.spawnParticle(Particle.DUST, box.getMinX(), y, z, 1, dust);
            player.spawnParticle(Particle.DUST, box.getMaxX(), y, z, 1, dust);
        }
    }

    private void describe(Player player, UUID frameId) {
        Frame frame = frames.get(frameId);
        tell(player, displayName(frame.templateId) + " frame " + frame.stage + "/" + blueprints.get(frame.templateId).items().size()
                + ", " + (int) Math.ceil(frame.health) + "/" + (int) Math.ceil(maxHealth(frame.templateId)) + " HP. Next: " + partLabel(frame.templateId, frame.stage)
                + " (hold it with a vehicle repair kit in the other hand).", NamedTextColor.YELLOW);
    }

    private void dismantle(Player player, UUID frameId) {
        Frame frame = frames.get(frameId);
        Entity anchor = plugin.getServer().getEntity(frameId);
        if (anchor == null) return;
        if (!mayBuild(player, frameBox(anchor, frame))) {
            tell(player, "You are not allowed to take apart a frame on this land.", NamedTextColor.RED);
            return;
        }

        for (int part = 0; part < frame.stage; part++) {
            ItemStack item = itemResolver.create(blueprints.get(frame.templateId).items().get(part), 1);
            player.getInventory().addItem(item).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
        removeFrame(anchor, frame);
        tell(player, "Frame taken apart, the parts are back in your inventory.", NamedTextColor.GREEN);
    }

    // ---------------------------------------------------------------- installation

    private void begin(Player player, Session session, EquipmentSlot partHand) {
        session.partHand = partHand;
        session.start = player.getLocation();
        session.totalTicks = blueprints.get(session.templateId).ticks().get(session.part);
        sessions.put(player.getUniqueId(), session);
        tell(player, "Assembling the " + partLabel(session.templateId, session.part) + "... stay still ("
                + session.totalTicks / 20 + "s).", NamedTextColor.GRAY);
        if (task == null) task = schedulerManager.runTimer(this::tick, TICK_PERIOD, TICK_PERIOD);
    }

    /** Nothing was taken yet, so cancelling only forgets the session. */
    public void cancel(Player player, String reason) {
        if (sessions.remove(player.getUniqueId()) == null) return;
        if (reason != null) tell(player, "Assembly cancelled: " + reason, NamedTextColor.RED);
        stopTimerIfIdle();
    }

    private void tick() {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player player = Bukkit.getPlayer(id);
            Session session = sessions.get(id);
            if (player == null) {
                sessions.remove(id);
                continue;
            }

            String problem = problem(player, session);
            if (problem != null) {
                cancel(player, problem);
                continue;
            }

            session.elapsed += (int) TICK_PERIOD;
            if (session.elapsed >= session.totalTicks) {
                sessions.remove(id);
                finish(player, session);
            } else {
                showProgress(player, session);
            }
        }
        stopTimerIfIdle();
    }

    private String problem(Player player, Session session) {
        if (player.isDead() || !player.getWorld().equals(session.start.getWorld())
                || player.getLocation().distanceSquared(session.start) > MAX_MOVE * MAX_MOVE) return "you moved.";

        ItemStack part = player.getInventory().getItem(session.partHand);
        if (!repairService.isVehicleKit(player.getInventory().getItem(kitHand(session.partHand))) || part.getType().isAir()
                || !itemResolver.matches(part, blueprints.get(session.templateId).items().get(session.part))) {
            return "keep the part and the kit in your hands.";
        }
        if (session.frameId != null) {
            Frame frame = frames.get(session.frameId);
            if (frame == null || frame.stage != session.part) return "the frame is gone.";
        }
        return null;
    }

    private void finish(Player player, Session session) {
        VehicleTemplate template = vehicleService.template(session.templateId);

        if (session.frameId == null) {
            if (!checkSpace(player, template, session.spot, session.spot.getYaw(), null)) return;
            if (!createFrame(player, session)) return;
        } else {
            Frame frame = frames.get(session.frameId);
            Entity anchor = plugin.getServer().getEntity(session.frameId);
            if (anchor == null) return;

            if (frame.stage == lastStage(session.templateId)) {
                if (!checkSpace(player, template, anchor.getLocation(), frame.yaw, frame)) return;
                Location location = anchor.getLocation();
                location.setYaw(frame.yaw);
                String error = vehicleService.spawn(session.templateId, location, false);
                if (error != null) {
                    tell(player, error, NamedTextColor.RED);
                    return;
                }
                removeFrame(anchor, frame);
                tell(player, template.displayName() + " is ready!", NamedTextColor.GREEN);
            } else {
                frame.stage++;
                anchor.getPersistentDataContainer().set(stageKey, PersistentDataType.INTEGER, frame.stage);
                removeDisplays(frame);
                spawnDisplays(anchor, frame);
                tell(player, "Installed. Next: " + partLabel(session.templateId, frame.stage) + ".", NamedTextColor.GREEN);
            }
        }

        consume(player, session.partHand);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 0.8f);
    }

    /** Takes one part and one kit use. */
    private void consume(Player player, EquipmentSlot partHand) {
        ItemStack part = player.getInventory().getItem(partHand);
        part.setAmount(part.getAmount() - 1);
        player.getInventory().setItem(partHand, part);

        ItemStack worn = repairService.consumeUse(player.getInventory().getItem(kitHand(partHand)));
        player.getInventory().setItem(kitHand(partHand), worn);
        if (worn == null) tell(player, "The vehicle repair kit is used up.", NamedTextColor.YELLOW);
    }

    private static EquipmentSlot kitHand(EquipmentSlot partHand) {
        return partHand == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
    }

    private void showProgress(Player player, Session session) {
        double progress = (double) session.elapsed / session.totalTicks;
        player.sendActionBar(ProgressBar.line("Assembling", progress));
        // Loud on purpose: other players can hear that a vehicle is being built.
        if (session.elapsed % 10 == 0) player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.8f, 1.6f);
    }

    private void stopTimerIfIdle() {
        if (sessions.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    // ---------------------------------------------------------------- frames

    private boolean createFrame(Player player, Session session) {
        VehicleTemplate template = vehicleService.template(session.templateId);
        float yaw = session.spot.getYaw();
        BoundingBox area = footprint(template, session.spot, yaw);
        Location at = session.spot.clone();
        at.setYaw(0.0f); // displays add their own yaw to the transformation

        Interaction anchor = at.getWorld().spawn(at, Interaction.class, entity -> {
            entity.setInteractionWidth((float) Math.min(area.getWidthX(), area.getWidthZ()));
            entity.setInteractionHeight((float) area.getHeight());
            entity.setPersistent(true);
            PersistentDataContainer data = entity.getPersistentDataContainer();
            data.set(templateKey, PersistentDataType.STRING, session.templateId);
            data.set(stageKey, PersistentDataType.INTEGER, 1);
            data.set(yawKey, PersistentDataType.FLOAT, yaw);
        });
        if (!anchor.isValid()) {
            tell(player, "The vehicle cannot be placed here.", NamedTextColor.RED);
            return false;
        }

        Frame frame = new Frame(session.templateId, yaw, 1);
        frame.health = maxHealth(session.templateId);
        frames.put(anchor.getUniqueId(), frame);
        spawnDisplays(anchor, frame);
        dropIn(anchor, frame);
        tell(player, "Hull placed. Next: " + partLabel(session.templateId, 1) + ".", NamedTextColor.GREEN);
        return true;
    }

    /** Index of the part that turns the frame into the real vehicle. */
    private int lastStage(String templateId) {
        return blueprints.get(templateId).items().size() - 1;
    }

    private void spawnDisplays(Entity anchor, Frame frame) {
        VehicleTemplate template = vehicleService.template(frame.templateId);
        frame.displays.add(spawnDisplay(anchor, template, template.modelItem(), template.modelTransform(),
                template.transformation(frame.yaw, 0.0)));
        if (frame.stage <= 1) return;

        if (template.helicopter() != null) {
            VehicleTemplate.Part rotor = template.helicopter().rotor();
            frame.displays.add(spawnDisplay(anchor, template, rotor.item(), rotor.transform(),
                    VehicleGeometry.rotor(rotor, frame.yaw, 0.0, false, 0.0)));
        } else {
            VehicleTemplate.Part turret = template.turret().part();
            frame.displays.add(spawnDisplay(anchor, template, turret.item(), turret.transform(),
                    VehicleGeometry.turret(template, frame.yaw, frame.yaw, 0.0)));
        }
    }

    private UUID spawnDisplay(Entity anchor, VehicleTemplate template, String item,
                              ItemDisplay.ItemDisplayTransform transform, Transformation transformation) {
        return anchor.getWorld().spawn(anchor.getLocation(), ItemDisplay.class, display -> {
            display.setItemStack(itemResolver.create(item, 1));
            display.setItemDisplayTransform(transform);
            display.setViewRange(template.viewRange());
            display.setPersistent(false);
            display.setTransformation(transformation);
        }).getUniqueId();
    }

    /** The new hull falls into place; only the model moves, so it needs no room above. */
    private void dropIn(Entity anchor, Frame frame) {
        if (!(plugin.getServer().getEntity(frame.displays.get(0)) instanceof ItemDisplay display)) return;

        Transformation rest = display.getTransformation();
        display.setTransformation(new Transformation(new Vector3f(rest.getTranslation()).add(0.0f, DROP_HEIGHT, 0.0f),
                rest.getLeftRotation(), rest.getScale(), rest.getRightRotation()));

        Location location = anchor.getLocation();
        schedulerManager.runLater(() -> {
            if (!display.isValid()) return;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(DROP_TICKS);
            display.setTransformation(rest);
        }, 3L);
        schedulerManager.runLater(() -> {
            location.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, 1.2f, 0.6f);
            location.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, location, 25, 1.5, 0.2, 1.5, 0.02);
        }, 3L + DROP_TICKS);
    }

    private void removeDisplays(Frame frame) {
        for (UUID id : frame.displays) {
            Entity display = plugin.getServer().getEntity(id);
            if (display != null) display.remove();
        }
        frame.displays.clear();
    }

    private void removeFrame(Entity anchor, Frame frame) {
        frames.remove(anchor.getUniqueId());
        removeDisplays(frame);
        anchor.remove();
    }

    /** Rebuilds the saved frames among the loaded entities (startup and reload). */
    public void loadExisting() {
        for (World world : plugin.getServer().getWorlds()) {
            for (Interaction entity : world.getEntitiesByClass(Interaction.class)) load(entity.getUniqueId());
        }
    }

    void load(UUID entityId) {
        if (frames.containsKey(entityId) || !(plugin.getServer().getEntity(entityId) instanceof Interaction anchor)) return;

        PersistentDataContainer data = anchor.getPersistentDataContainer();
        String templateId = data.get(templateKey, PersistentDataType.STRING);
        if (templateId == null) return;
        if (!blueprints.containsKey(templateId)) {
            plugin.getLogger().warning("A vehicle frame uses '" + templateId + "', which is not in gameplay/assembly.yml; it is left alone.");
            return;
        }

        Frame frame = new Frame(templateId, data.getOrDefault(yawKey, PersistentDataType.FLOAT, 0.0f),
                data.getOrDefault(stageKey, PersistentDataType.INTEGER, 1));
        frame.health = data.getOrDefault(healthKey, PersistentDataType.DOUBLE, maxHealth(templateId));
        frames.put(entityId, frame);
        spawnDisplays(anchor, frame);
    }

    /** The frame left the world (chunk unload, /kill): drop its models. */
    void onRemoved(Entity anchor) {
        Frame frame = frames.remove(anchor.getUniqueId());
        if (frame == null) return;
        // The removal event is still running, so the displays go next tick.
        schedulerManager.runSync(() -> removeDisplays(frame));
    }

    /** Gameplay shutdown or reload: the frames stay in the world, their models are removed. */
    public void shutdown() {
        sessions.clear();
        stopTimerIfIdle();
        frames.values().forEach(this::removeDisplays);
        frames.clear();
    }

    // ---------------------------------------------------------------- damage

    private double maxHealth(String templateId) {
        return vehicleService.template(templateId).durability().health() * healthRatio;
    }

    /** First frame crossed by a shot, or null (see {@link VehicleTargets}). */
    VehicleTargets.Hit rayTrace(World world, Vector from, Vector direction, double length, UUID ignoredId) {
        Vector unit = direction.clone().normalize();
        VehicleTargets.Hit best = null;

        for (Map.Entry<UUID, Frame> entry : frames.entrySet()) {
            Entity anchor = plugin.getServer().getEntity(entry.getKey());
            if (entry.getKey().equals(ignoredId) || anchor == null || !anchor.getWorld().equals(world)) continue;

            BoundingBox box = frameBox(anchor, entry.getValue());
            double distance = 0.0;
            if (!box.contains(from)) {
                RayTraceResult result = box.rayTrace(from, unit, length);
                if (result == null) continue;
                distance = result.getHitPosition().distance(from);
            }
            if (best == null || distance < best.distance()) {
                best = new VehicleTargets.Hit(entry.getKey(), from.clone().add(unit.clone().multiply(distance)), distance);
            }
        }
        return best;
    }

    void explode(Location origin, double radius, double damage, boolean reduceWithDistance) {
        for (Map.Entry<UUID, Frame> entry : new ArrayList<>(frames.entrySet())) {
            Entity anchor = plugin.getServer().getEntity(entry.getKey());
            if (anchor == null || !anchor.getWorld().equals(origin.getWorld())) continue;

            BoundingBox box = frameBox(anchor, entry.getValue());
            Vector point = origin.toVector();
            Vector closest = Vector.getMaximum(box.getMin(), Vector.getMinimum(box.getMax(), point));
            double distance = closest.distance(point);
            if (distance > radius) continue;

            damage(entry.getKey(), DamageKind.EXPLOSION, reduceWithDistance ? damage * Math.max(0.0, 1.0 - distance / radius) : damage);
        }
    }

    /** A frame has the armor of the finished vehicle. */
    void damage(UUID frameId, DamageKind kind, double amount) {
        Frame frame = frames.get(frameId);
        Entity anchor = plugin.getServer().getEntity(frameId);
        if (frame == null || anchor == null || frame.health <= 0.0) return;

        double dealt = amount * vehicleService.template(frame.templateId).durability().multipliers().get(kind);
        if (dealt <= 0.0) return;

        frame.health -= dealt;
        anchor.getPersistentDataContainer().set(healthKey, PersistentDataType.DOUBLE, frame.health);
        // Next tick: this can run inside a damage event or while frames are being iterated.
        if (frame.health <= 0.0) schedulerManager.runSync(() -> destroy(frameId));
    }

    /** Each installed part has a chance to survive and drop. */
    private void destroy(UUID frameId) {
        Frame frame = frames.get(frameId);
        Entity anchor = plugin.getServer().getEntity(frameId);
        if (frame == null || anchor == null) return;

        Location at = anchor.getLocation().add(0.0, 1.0, 0.0);
        for (int part = 0; part < frame.stage; part++) {
            if (ThreadLocalRandom.current().nextDouble() < dropChance) {
                at.getWorld().dropItemNaturally(at, itemResolver.create(blueprints.get(frame.templateId).items().get(part), 1));
            }
        }
        removeFrame(anchor, frame);
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.8f);
    }

    // ---------------------------------------------------------------- text

    private String displayName(String templateId) {
        return vehicleService.template(templateId).displayName();
    }

    private String partLabel(String templateId, int part) {
        return displayName(templateId) + " " + blueprints.get(templateId).names().get(part).replace('_', ' ');
    }

    private void tell(Player player, String message, NamedTextColor color) {
        player.sendMessage(Component.text(message, color));
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
