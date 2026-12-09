package me.model.arsenalWorkshop.vehicle;

import io.papermc.paper.entity.TeleportFlag;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.repair.RepairTarget;
import me.model.arsenalWorkshop.weapon.service.RocketService;
import me.model.arsenalWorkshop.weapon.service.WeaponScopeService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Drivable vehicles. Each vehicle is an invisible living "base" entity that does the physics (vanilla gravity,
 * collision and step-up; the plugin only sets its velocity) with an {@link ItemDisplay} riding it that shows the
 * model. The display is a passenger, so the client moves it together with the base and no per-tick packet is
 * needed for it; it is only touched when the heading changes.
 *
 * <p>The driver rides the base itself. A mob only has one seat position, so every extra seat is an invisible
 * marker armor stand that is created when somebody sits down, teleported along with the vehicle while it moves
 * (one packet per occupied seat per tick) and removed when the rider leaves.
 *
 * <p>One timer exists only while a vehicle is steered or still rolling; parked vehicles cost nothing. Only ids
 * and numbers are kept. Vehicles are persistent: the base entity stays in the world with its state (heading, health,
 * loaded shells, chest) in its persistent data, and the models and runtime are rebuilt when it is loaded again.
 */
public final class VehicleService {
    /** Below this speed (blocks/tick) a vehicle nobody steers counts as stopped. */
    private static final double STOP_SPEED = 0.002;
    /** Smallest heading change (degrees) that is worth a model packet. */
    private static final double MODEL_YAW_EPSILON = 0.4;
    /** Client-side smoothing of the model rotation, in ticks. */
    private static final int MODEL_INTERPOLATION_TICKS = 2;
    /** Ticks off the ground during which the controls still work (slopes and steps make the base hop). */
    private static final int COYOTE_TICKS = 3;
    /** If the vehicle got less than this share of its speed done, something is in the way. */
    private static final double BLOCKED_RATIO = 0.6;
    /** First guess of how far a rider hangs below the marker armor stand they sit on; measured for real by {@link #calibrateSeat}. */
    private static final double SEAT_LIFT = 0.6;
    /** Ticks to wait after boarding before measuring where the rider's feet really are. */
    private static final long CALIBRATE_DELAY_TICKS = 2L;
    /** Smallest turret or gun change (degrees) that is worth a packet. */
    private static final double PART_EPSILON = 0.3;
    /** Plausible height of the seat attach point above the vehicle origin; anything else means the measurement failed. */
    private static final double MAX_ATTACH_HEIGHT = 8.0;
    private static final double MIN_ATTACH_HEIGHT = 0.1;
    private static final long CALIBRATE_RETRY_TICKS = 10L;
    private static final long ACTION_GAP_MILLIS = 150L;
    private static final int STATUS_PERIOD_TICKS = 5;
    /** A vehicle that rolls further than this (blocks) interrupts its repair. */
    private static final double REPAIR_MAX_DRIFT = 1.0;
    /** Seat index of the driver's seat (the extra seats are 0..n-1). */
    private static final int DRIVER_SEAT = -1;
    /** Returned when every seat is taken. */
    private static final int NO_SEAT = -2;

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver itemResolver;
    private final VehicleRegistry registry;
    private final RocketService rocketService;
    private final VehicleHotbar hotbar;
    private final WeaponScopeService scopeService;
    private final java.util.Set<UUID> hidden = new java.util.HashSet<>();
    private final Map<UUID, Long> lastAction = new java.util.HashMap<>();
    private final NamespacedKey templateKey;
    private final NamespacedKey yawKey;
    private final NamespacedKey turretKey;
    private final NamespacedKey healthKey;
    private final NamespacedKey loadedKey;
    private final NamespacedKey storageKey;

    /** base entity id -> vehicle. */
    private final Map<UUID, VehicleRuntime> vehicles = new HashMap<>();
    /** player id -> base entity id of the vehicle they sit in (any seat). */
    private final Map<UUID, UUID> riders = new HashMap<>();
    /** extra seat carrier entity id -> base entity id. */
    private final Map<UUID, UUID> carriers = new HashMap<>();
    private BukkitTask task;
    /** Measured distance from a seat armor stand down to the rider's feet. */
    private double seatLift = SEAT_LIFT;

    public VehicleService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver itemResolver, VehicleRegistry registry, RocketService rocketService, VehicleHotbar hotbar,
                          WeaponScopeService scopeService) {
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService");
        this.yawKey = new NamespacedKey(plugin, "vehicle_yaw");
        this.turretKey = new NamespacedKey(plugin, "vehicle_turret_yaw");
        this.healthKey = new NamespacedKey(plugin, "vehicle_health");
        this.loadedKey = new NamespacedKey(plugin, "vehicle_loaded");
        this.storageKey = new NamespacedKey(plugin, "vehicle_storage");
        this.hotbar = Objects.requireNonNull(hotbar, "hotbar");
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.rocketService = Objects.requireNonNull(rocketService, "rocketService");
        this.templateKey = new NamespacedKey(plugin, "vehicle");
    }

    public Collection<VehicleTemplate> templates() {
        return registry.values();
    }

    public int count() {
        return vehicles.size();
    }

    public VehicleTemplate template(String id) {
        return registry.get(id);
    }

    /** True if a vehicle's hitbox reaches into the box (world coordinates). */
    boolean overlaps(World world, BoundingBox area) {
        for (VehicleRuntime vehicle : vehicles.values()) {
            Entity base = plugin.getServer().getEntity(vehicle.baseId);
            if (base == null || !base.getWorld().equals(world)) continue;
            if (VehicleAssemblyService.footprint(vehicle.template, base.getLocation(), vehicle.yaw).overlaps(area)) return true;
        }
        return false;
    }

    /** True for the base entity of a vehicle (the thing you right click). */
    public boolean isVehicle(Entity entity) {
        return vehicles.containsKey(entity.getUniqueId());
    }

    /** True for the base entity or an extra seat entity of a vehicle (the thing a rider dismounts from). */
    public boolean isVehiclePart(Entity entity) {
        return vehicles.containsKey(entity.getUniqueId()) || carriers.containsKey(entity.getUniqueId());
    }

    public boolean isRiding(Player player) {
        return riders.containsKey(player.getUniqueId());
    }

    /** @return null on success, otherwise the reason for the sender. */
    public String spawn(String templateId, Location location) {
        VehicleTemplate template = registry.get(templateId);
        if (template == null) return "Unknown vehicle: " + templateId;

        World world = location.getWorld();
        if (world == null) return "That location has no world.";

        Entity spawned = world.spawnEntity(location, template.baseEntity(), CreatureSpawnEvent.SpawnReason.CUSTOM,
                entity -> configureBase((LivingEntity) entity, template));
        if (!spawned.isValid()) return "The vehicle could not be spawned here.";

        String error = attach((LivingEntity) spawned, template, location.getYaw());
        if (error != null) {
            spawned.remove();
            return error;
        }
        VehicleRuntime vehicle = vehicles.get(spawned.getUniqueId());
        saveState(vehicle, spawned);
        return null;
    }

    /** Gives a base entity its model and runtime (after spawning, or when a saved vehicle is loaded again). */
    private String attach(LivingEntity spawned, VehicleTemplate template, float yaw) {
        World world = spawned.getWorld();
        Location location = spawned.getLocation();

        // A display's own yaw is added to its transformation rotation, so the displays are spawned facing 0.
        Location flat = new Location(world, location.getX(), location.getY(), location.getZ(), 0.0f, 0.0f);

        List<ItemDisplay> displays = new ArrayList<>();
        displays.add(world.spawn(flat, ItemDisplay.class, entity -> configureDisplay(entity, template, yaw)));
        if (template.turret() != null) {
            displays.add(world.spawn(flat, ItemDisplay.class, entity -> configurePart(entity, template, template.turret().part())));
        }
        if (template.gun() != null) {
            displays.add(world.spawn(flat, ItemDisplay.class, entity -> configurePart(entity, template, template.gun().part())));
        }

        for (ItemDisplay display : displays) {
            if (display.isValid() && spawned.addPassenger(display)) continue;

            displays.forEach(Entity::remove);
            return "The vehicle model could not be attached.";
        }

        UUID turretId = template.turret() == null ? null : displays.get(1).getUniqueId();
        UUID gunId = template.gun() == null ? null : displays.get(template.turret() == null ? 1 : 2).getUniqueId();

        VehicleRuntime runtime = new VehicleRuntime(template, spawned.getUniqueId(), displays.get(0).getUniqueId(), turretId, gunId,
                yaw, location.getX(), location.getZ());
        if (template.storageRows() > 0) {
            runtime.storage = new VehicleStorageHolder(spawned.getUniqueId(), template.storageRows(), template.displayName()).getInventory();
        }
        vehicles.put(spawned.getUniqueId(), runtime);

        // The turret and gun need the real seat attach height, which is only known once the passengers are placed.
        if (turretId != null) {
            UUID baseId = spawned.getUniqueId();
            schedulerManager.runLater(() -> calibrateParts(baseId), CALIBRATE_DELAY_TICKS);
        }
        return null;
    }

    private void configureBase(LivingEntity base, VehicleTemplate template) {
        base.setInvisible(true);
        base.setInvulnerable(true);
        base.setSilent(true);
        base.setPersistent(true);
        base.setRemoveWhenFarAway(false);
        base.setCollidable(false);
        base.setCanPickupItems(false);
        // Unaware mobs have no AI but keep their physics (gravity, knockback), which is what drives the vehicle.
        if (base instanceof Mob mob) mob.setAware(false);

        setAttribute(base, Attribute.SCALE, template.baseScale());
        setAttribute(base, Attribute.STEP_HEIGHT, template.stepHeight());

        base.getPersistentDataContainer().set(templateKey, PersistentDataType.STRING, template.id());
    }

    private void setAttribute(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private void configureDisplay(ItemDisplay display, VehicleTemplate template, double yaw) {
        display.setItemStack(itemResolver.create(template.modelItem(), 1));
        display.setItemDisplayTransform(template.modelTransform());
        display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display.setViewRange(template.turret() == null ? template.viewRange() : 0.0f);
        display.setPersistent(false);
        display.setInvulnerable(true);
        display.setTransformation(template.transformation(yaw, 0.0));
    }

    /** Turret and gun displays start hidden (view range 0) until their height is calibrated. */
    private void configurePart(ItemDisplay display, VehicleTemplate template, VehicleTemplate.Part part) {
        display.setItemStack(itemResolver.create(part.item(), 1));
        display.setItemDisplayTransform(part.transform());
        display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display.setViewRange(0.0f);
        display.setPersistent(false);
        display.setInvulnerable(true);
    }

    // ---------------------------------------------------------------- riders

    /**
     * Puts the player in the free seat nearest to where they clicked. A click can only land inside the base
     * entity's hitbox, so seats outside it are reached by the next free seat when the nearer ones are taken.
     *
     * @param clicked the clicked point relative to the base entity's position (from the interact event)
     * @return null on success, otherwise the reason for the player
     */
    public String enter(Player player, Entity base, Vector clicked) {
        VehicleRuntime vehicle = vehicles.get(base.getUniqueId());
        if (vehicle == null) return "That is not a vehicle.";
        if (player.isInsideVehicle()) return "You are already riding something.";

        int seat = nearestFreeSeat(vehicle, clicked);
        if (seat == NO_SEAT) return "This vehicle is full.";
        if (seat == DRIVER_SEAT) return enterDriverSeat(vehicle, base, player);
        return enterSeat(vehicle, base, seat, player);
    }

    /** Free seat closest to the click, seen from above and in the vehicle's frame; {@link #DRIVER_SEAT}, a seat index, or {@link #NO_SEAT}. */
    private int nearestFreeSeat(VehicleRuntime vehicle, Vector clicked) {
        double radians = Math.toRadians(vehicle.yaw);
        double forward = clicked.getX() * -Math.sin(radians) + clicked.getZ() * Math.cos(radians);
        double right = clicked.getX() * -Math.cos(radians) + clicked.getZ() * -Math.sin(radians);

        int best = NO_SEAT;
        double bestDistance = Double.MAX_VALUE;

        if (vehicle.driverId == null) { // the driver sits at the vehicle's centre
            best = DRIVER_SEAT;
            bestDistance = right * right + forward * forward;
        }

        List<VehicleTemplate.Seat> seats = vehicle.template.seats();
        for (int index = 0; index < seats.size(); index++) {
            if (vehicle.seatOccupants[index] != null) continue;

            Vector3f offset = seats.get(index).offset();
            double distance = (right - offset.x) * (right - offset.x) + (forward - offset.z) * (forward - offset.z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = index;
            }
        }
        return best;
    }

    private String enterDriverSeat(VehicleRuntime vehicle, Entity base, Player player) {
        if (!base.addPassenger(player)) return "You cannot get in right now.";

        vehicle.driverId = player.getUniqueId();
        riders.put(player.getUniqueId(), vehicle.baseId);
        hide(player, vehicle.template);
        if (vehicle.template.cannon() != null) hotbar.take(player);
        ensureTimer();
        return null;
    }

    private String enterSeat(VehicleRuntime vehicle, Entity base, int index, Player player) {
        VehicleTemplate.Seat seat = vehicle.template.seats().get(index);
        Location at = seatLocation(base.getWorld(), base.getX(), base.getY(), base.getZ(), vehicle.yaw, seat);

        ArmorStand carrier = base.getWorld().spawn(at, ArmorStand.class, stand -> {
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.setSilent(true);
            stand.setInvulnerable(true);
            stand.setPersistent(false);
        });

        if (!carrier.isValid() || !carrier.addPassenger(player)) {
            carrier.remove();
            return "You cannot get in right now.";
        }

        vehicle.seatEntityIds[index] = carrier.getUniqueId();
        vehicle.seatOccupants[index] = player.getUniqueId();
        carriers.put(carrier.getUniqueId(), vehicle.baseId);
        riders.put(player.getUniqueId(), vehicle.baseId);
        hide(player, vehicle.template);
        if (vehicle.hasController()) ensureTimer();

        UUID baseId = vehicle.baseId;
        UUID carrierId = carrier.getUniqueId();
        UUID playerId = player.getUniqueId();
        schedulerManager.runLater(() -> calibrateSeat(baseId, index, carrierId, playerId), CALIBRATE_DELAY_TICKS);
        return null;
    }

    /**
     * Measures how far the rider's feet really hang below the seat armor stand and, if that differs from the
     * guess, corrects every seat of this vehicle at once (the first rider would otherwise sit at the wrong height).
     */
    private void calibrateSeat(UUID baseId, int index, UUID carrierId, UUID playerId) {
        VehicleRuntime vehicle = vehicles.get(baseId);
        if (vehicle == null || !playerId.equals(vehicle.seatOccupants[index]) || !carrierId.equals(vehicle.seatEntityIds[index])) return;

        Entity carrier = plugin.getServer().getEntity(carrierId);
        Entity base = plugin.getServer().getEntity(baseId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (carrier == null || base == null || player == null) return;

        double measured = carrier.getY() - player.getY();
        if (measured < -1.0 || measured > 2.0) return; // nonsense (still teleporting), keep the old value

        seatLift = measured;
        updateSeats(vehicle, base, base.getX(), base.getZ());
    }

    /** The player left their seat (sneak, quit, teleport, death or the vehicle went away). */
    public void onDismount(Player player) {
        UUID id = player.getUniqueId();
        UUID baseId = dropRider(id);
        lastAction.remove(id);
        releaseControls(player);
        if (baseId == null) return;

        VehicleRuntime vehicle = vehicles.get(baseId);
        if (vehicle == null) return;
        saveState(vehicle);

        if (id.equals(vehicle.driverId)) {
            vehicle.driverId = null;
            return;
        }

        for (int index = 0; index < vehicle.seatOccupants.length; index++) {
            if (id.equals(vehicle.seatOccupants[index])) {
                releaseSeat(vehicle, index);
                return;
            }
        }
    }

    /** Frees an extra seat; its carrier is removed next tick (this may run inside a dismount event). */
    private void releaseSeat(VehicleRuntime vehicle, int index) {
        UUID occupant = vehicle.seatOccupants[index];
        if (occupant != null) dropRider(occupant);
        vehicle.seatOccupants[index] = null;

        UUID carrierId = vehicle.seatEntityIds[index];
        vehicle.seatEntityIds[index] = null;
        if (carrierId == null) return;

        carriers.remove(carrierId);
        schedulerManager.runSync(() -> removeEntity(carrierId));
    }

    /** The base entity was removed by somebody else (chunk unload, /kill): drop the rest of the vehicle. */
    public void onBaseRemoved(Entity base) {
        VehicleRuntime vehicle = vehicles.get(base.getUniqueId());
        if (vehicle == null) return;
        saveState(vehicle, base);
        saveStorage(vehicle.baseId);
        closeStorage(vehicle);
        vehicles.remove(vehicle.baseId);

        List<UUID> leftovers = forgetRiders(vehicle);
        leftovers.addAll(partIds(vehicle));
        // The removal event is still running, so the other parts go next tick (a chunk unload takes them anyway).
        schedulerManager.runSync(() -> leftovers.forEach(this::removeEntity));
    }

    /** What a repair kit sees of this vehicle, or null if the entity is not one. */
    public RepairTarget repairTarget(UUID vehicleId) {
        VehicleRuntime vehicle = vehicles.get(vehicleId);
        Entity base = plugin.getServer().getEntity(vehicleId);
        if (vehicle == null || base == null) return null;

        Location start = base.getLocation();
        return new RepairTarget() {
            @Override
            public double health() {
                return vehicle.health;
            }

            @Override
            public double maxHealth() {
                return vehicle.template.durability().health();
            }

            @Override
            public double fullSeconds() {
                return vehicle.template.durability().repairSeconds();
            }

            @Override
            public boolean canContinue(Player player) {
                Entity current = plugin.getServer().getEntity(vehicleId);
                return vehicles.get(vehicleId) == vehicle && !vehicle.destroyed && current != null
                        && current.getWorld().equals(start.getWorld()) && current.getWorld().equals(player.getWorld())
                        && current.getLocation().distanceSquared(start) <= REPAIR_MAX_DRIFT * REPAIR_MAX_DRIFT;
            }

            @Override
            public void restore() {
                vehicle.health = maxHealth();
                saveState(vehicle);
            }
        };
    }

    /** Hides a rider from everyone else, for vehicles that cover their crew (as the drone does with its pilot). */
    private void hide(Player player, VehicleTemplate template) {
        if (!template.hideRiders()) return;

        hidden.add(player.getUniqueId());
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (!other.equals(player)) other.hidePlayer(plugin, player);
        }
    }

    /** Forgets that the player rides a vehicle and shows them again. @return the vehicle they were in, or null. */
    private UUID dropRider(UUID playerId) {
        UUID baseId = riders.remove(playerId);
        Player player = hidden.remove(playerId) ? plugin.getServer().getPlayer(playerId) : null;
        if (player != null) {
            for (Player other : plugin.getServer().getOnlinePlayers()) {
                if (!other.equals(player)) other.showPlayer(plugin, player);
            }
        }
        return baseId;
    }

    /** Somebody who joins must not see riders that are hidden. */
    void hideRidersFrom(Player viewer) {
        for (UUID id : hidden) {
            Player rider = plugin.getServer().getPlayer(id);
            if (rider != null && !rider.equals(viewer)) viewer.hidePlayer(plugin, rider);
        }
    }

    void onBaseDied(Entity base) {
        VehicleRuntime vehicle = vehicles.get(base.getUniqueId());
        if (vehicle != null) remove(vehicle);
    }

    /** Debug text: where the player's feet are relative to the vehicle origin (in the vehicle's frame) and where the seat is meant to be. */
    public String describeRide(Player player) {
        UUID baseId = riders.get(player.getUniqueId());
        VehicleRuntime vehicle = baseId == null ? null : vehicles.get(baseId);
        Entity base = baseId == null ? null : plugin.getServer().getEntity(baseId);
        if (vehicle == null || base == null) return "You are not riding a vehicle.";

        String seat = "the driver's seat";
        for (int index = 0; index < vehicle.seatOccupants.length; index++) {
            if (player.getUniqueId().equals(vehicle.seatOccupants[index])) {
                Vector3f offset = vehicle.template.seats().get(index).offset();
                seat = String.format(java.util.Locale.ROOT, "extra seat %d (configured right %.2f, up %.2f, forward %.2f)", index + 1, offset.x, offset.y, offset.z);
            }
        }

        double radians = Math.toRadians(vehicle.yaw);
        double dx = player.getX() - base.getX();
        double dz = player.getZ() - base.getZ();
        double forward = dx * -Math.sin(radians) + dz * Math.cos(radians);
        double right = dx * -Math.cos(radians) + dz * -Math.sin(radians);

        return String.format(java.util.Locale.ROOT,
                "'%s', %s: your feet are right %.2f, up %.2f, forward %.2f from the vehicle origin (base %s, base.scale %.2f, seat lift %.2f).",
                vehicle.template.id(), seat, right, player.getY() - base.getY(), forward,
                vehicle.template.baseEntity(), vehicle.template.baseScale(), seatLift);
    }

    /** Removes the vehicle the player sits in, or the nearest one within {@code radius}. @return false if none. */
    public boolean removeNear(Player player, double radius) {
        UUID ridden = riders.get(player.getUniqueId());
        VehicleRuntime target = ridden == null ? null : vehicles.get(ridden);

        if (target == null) {
            double best = radius * radius;
            for (VehicleRuntime vehicle : vehicles.values()) {
                Entity base = plugin.getServer().getEntity(vehicle.baseId);
                if (base == null || !base.getWorld().equals(player.getWorld())) continue;

                double distance = base.getLocation().distanceSquared(player.getLocation());
                if (distance <= best) {
                    best = distance;
                    target = vehicle;
                }
            }
        }

        if (target == null) return false;
        remove(target);
        return true;
    }

    /** Removes every vehicle (plugin disable, reload, command). @return how many were removed. */
    public int clear() {
        int removed = vehicles.size();
        for (VehicleRuntime vehicle : new ArrayList<>(vehicles.values())) remove(vehicle);
        vehicles.clear();
        riders.clear();
        carriers.clear();
        cancelTimer();
        return removed;
    }

    /** Removes the vehicle at once. The maps are cleaned first, so the dismount events of the ejected riders find nothing to do. */
    private void remove(VehicleRuntime vehicle) {
        closeStorage(vehicle);
        Entity base = plugin.getServer().getEntity(vehicle.baseId);
        if (base != null && vehicle.storage != null) {
            for (ItemStack item : vehicle.storage.getContents()) {
                if (item != null && !item.isEmpty()) base.getWorld().dropItemNaturally(base.getLocation().add(0.0, 1.0, 0.0), item);
            }
            vehicle.storage.clear();
        }
        vehicles.remove(vehicle.baseId);

        List<UUID> parts = forgetRiders(vehicle);
        parts.addAll(partIds(vehicle));
        parts.add(vehicle.baseId);
        parts.forEach(this::removeEntity);
    }

    /** Forgets every rider and extra seat of the vehicle. @return the carrier entity ids, still to be removed. */
    private List<UUID> forgetRiders(VehicleRuntime vehicle) {
        List<UUID> carrierIds = new ArrayList<>();

        if (vehicle.driverId != null) {
            dropRider(vehicle.driverId);
            Player driver = plugin.getServer().getPlayer(vehicle.driverId);
            if (driver != null) releaseControls(driver);
        }
        vehicle.driverId = null;

        for (int index = 0; index < vehicle.seatOccupants.length; index++) {
            if (vehicle.seatOccupants[index] != null) dropRider(vehicle.seatOccupants[index]);
            vehicle.seatOccupants[index] = null;

            UUID carrierId = vehicle.seatEntityIds[index];
            vehicle.seatEntityIds[index] = null;
            if (carrierId == null) continue;

            carriers.remove(carrierId);
            carrierIds.add(carrierId);
        }

        vehicle.speed = 0.0;
        return carrierIds;
    }

    /** The model, turret and gun displays of a vehicle. */
    private List<UUID> partIds(VehicleRuntime vehicle) {
        List<UUID> ids = new ArrayList<>();
        ids.add(vehicle.displayId);
        if (vehicle.turretId != null) ids.add(vehicle.turretId);
        if (vehicle.gunId != null) ids.add(vehicle.gunId);
        return ids;
    }

    private void removeEntity(UUID id) {
        Entity entity = plugin.getServer().getEntity(id);
        if (entity == null) return;
        entity.eject();
        entity.remove();
    }

    // ---------------------------------------------------------------- persistence

    /** Rebuilds saved vehicles among the loaded entities (startup and reload). */
    public void loadExisting() {
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) load(entity.getUniqueId());
        }
    }

    /** Brings a saved vehicle back if the entity is one and is not running yet. */
    void load(UUID entityId) {
        if (vehicles.containsKey(entityId) || !(plugin.getServer().getEntity(entityId) instanceof LivingEntity base)) return;

        PersistentDataContainer data = base.getPersistentDataContainer();
        String templateId = data.get(templateKey, PersistentDataType.STRING);
        if (templateId == null) return;

        if (templateId.equals("test_tank") && registry.get(templateId) == null) templateId = "heavy_tank"; // renamed

        VehicleTemplate template = registry.get(templateId);
        if (template == null) {
            plugin.getLogger().warning("A saved vehicle uses the unknown or skipped template '" + templateId + "'; it is left alone.");
            return;
        }

        configureBase(base, template);
        float yaw = data.getOrDefault(yawKey, PersistentDataType.FLOAT, base.getLocation().getYaw());
        String error = attach(base, template, yaw);
        if (error != null) {
            plugin.getLogger().warning("A saved vehicle could not be restored: " + error);
            return;
        }

        VehicleRuntime vehicle = vehicles.get(entityId);
        vehicle.turretYaw = data.getOrDefault(turretKey, PersistentDataType.FLOAT, yaw);
        vehicle.health = Math.min(vehicle.health, data.getOrDefault(healthKey, PersistentDataType.DOUBLE, vehicle.health));
        vehicle.loaded = Math.min(vehicle.loaded, data.getOrDefault(loadedKey, PersistentDataType.INTEGER, vehicle.loaded));
        loadStorage(vehicle, base);
        if (vehicle.isSmoking()) ensureTimer();
    }

    private void saveState(VehicleRuntime vehicle, Entity base) {
        PersistentDataContainer data = base.getPersistentDataContainer();
        data.set(yawKey, PersistentDataType.FLOAT, (float) vehicle.yaw);
        data.set(turretKey, PersistentDataType.FLOAT, (float) vehicle.turretYaw);
        data.set(healthKey, PersistentDataType.DOUBLE, vehicle.health);
        data.set(loadedKey, PersistentDataType.INTEGER, vehicle.loaded);
    }

    private void saveState(VehicleRuntime vehicle) {
        Entity base = plugin.getServer().getEntity(vehicle.baseId);
        if (base != null) saveState(vehicle, base);
    }

    /** Writes the chest contents into the base entity. */
    void saveStorage(UUID vehicleId) {
        VehicleRuntime vehicle = vehicles.get(vehicleId);
        Entity base = plugin.getServer().getEntity(vehicleId);
        if (vehicle == null || vehicle.storage == null || base == null) return;

        ItemStack[] contents = vehicle.storage.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (contents[slot] == null) contents[slot] = ItemStack.empty();
        }
        base.getPersistentDataContainer().set(storageKey, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(contents));
    }

    private void loadStorage(VehicleRuntime vehicle, Entity base) {
        byte[] bytes = base.getPersistentDataContainer().get(storageKey, PersistentDataType.BYTE_ARRAY);
        if (bytes == null) return;

        ItemStack[] contents = ItemStack.deserializeItemsFromBytes(bytes);
        for (int slot = 0; slot < contents.length; slot++) {
            if (contents[slot] == null || contents[slot].isEmpty()) continue;
            if (vehicle.storage != null && slot < vehicle.storage.getSize()) vehicle.storage.setItem(slot, contents[slot]);
            else base.getWorld().dropItemNaturally(base.getLocation(), contents[slot]); // the chest was made smaller
        }
    }

    private void closeStorage(VehicleRuntime vehicle) {
        if (vehicle.storage != null) new ArrayList<>(vehicle.storage.getViewers()).forEach(HumanEntity::closeInventory);
    }

    /** Opens the chest next tick (this is called from click events). */
    public void openStorage(Player player, UUID vehicleId) {
        VehicleRuntime vehicle = vehicles.get(vehicleId);
        if (vehicle == null || vehicle.storage == null) {
            player.sendMessage("This vehicle has no storage.");
            return;
        }
        if (vehicle.sighted && player.getUniqueId().equals(vehicle.driverId)) toggleSight(player, vehicle, System.currentTimeMillis());
        schedulerManager.runSync(() -> {
            if (player.isOnline() && vehicles.get(vehicleId) == vehicle) player.openInventory(vehicle.storage);
        });
    }

    /** Stops running the vehicle but leaves it in the world, to be loaded again later. */
    private void detach(VehicleRuntime vehicle) {
        Entity base = plugin.getServer().getEntity(vehicle.baseId);
        closeStorage(vehicle);
        if (base != null) {
            saveState(vehicle, base);
            saveStorage(vehicle.baseId);
        }
        vehicles.remove(vehicle.baseId);

        List<UUID> parts = forgetRiders(vehicle);
        parts.addAll(partIds(vehicle));
        parts.forEach(this::removeEntity);
        if (base != null) base.eject();
    }

    /** Plugin disable and reload: every vehicle stays in the world. */
    public void shutdown() {
        for (VehicleRuntime vehicle : new ArrayList<>(vehicles.values())) detach(vehicle);
        riders.clear();
        carriers.clear();
        cancelTimer();
    }

    // ---------------------------------------------------------------- timer

    private void ensureTimer() {
        if (task == null) task = schedulerManager.runTimer(this::tick, 1L, 1L);
    }

    private void cancelTimer() {
        if (task == null) return;
        task.cancel();
        task = null;
    }

    private void tick() {
        boolean anyActive = false;
        List<VehicleRuntime> lost = null;

        for (VehicleRuntime vehicle : vehicles.values()) {
            if (!vehicle.isActive()) continue;

            Entity base = plugin.getServer().getEntity(vehicle.baseId);
            if (base == null || !base.isValid()) {
                if (lost == null) lost = new ArrayList<>();
                lost.add(vehicle);
                continue;
            }

            tickVehicle(vehicle, base);
            tickStatus(vehicle, base);
            if (vehicle.isActive()) anyActive = true;
        }

        if (lost != null) lost.forEach(this::detach);
        if (!anyActive) cancelTimer();
    }

    private void tickVehicle(VehicleRuntime vehicle, Entity base) {
        VehicleTemplate template = vehicle.template;
        Player controller = findController(vehicle);

        double x = base.getX();
        double z = base.getZ();
        double radians = Math.toRadians(vehicle.yaw);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);

        // Walls and steep climbs: if the base got less far than commanded last tick, the speed was not real.
        if (vehicle.speed != 0.0) {
            double progress = (x - vehicle.lastX) * forwardX + (z - vehicle.lastZ) * forwardZ;
            if (vehicle.speed > 0 && progress < vehicle.speed * BLOCKED_RATIO) vehicle.speed = Math.max(progress, 0.0);
            else if (vehicle.speed < 0 && progress > vehicle.speed * BLOCKED_RATIO) vehicle.speed = Math.min(progress, 0.0);
        }

        if (base.isOnGround()) vehicle.airTicks = 0;
        else vehicle.airTicks++;

        float throttle = 0.0f;
        float steer = 0.0f;
        boolean handbrake = false;
        if (controller != null) {
            Input input = controller.getCurrentInput();
            throttle = (input.isForward() ? 1.0f : 0.0f) - (input.isBackward() ? 1.0f : 0.0f);
            steer = (input.isRight() ? 1.0f : 0.0f) - (input.isLeft() ? 1.0f : 0.0f);
            handbrake = input.isJump();
        }

        boolean controllable = vehicle.airTicks <= COYOTE_TICKS;
        if (controllable) vehicle.speed = nextSpeed(template, vehicle.speed, throttle, handbrake);

        double previousYaw = vehicle.yaw;
        if (steer != 0.0f && controllable) {
            double factor = template.turnInPlace() ? 1.0 : Math.min(1.0, Math.abs(vehicle.speed) / (template.maxSpeed() * 0.25));
            if (vehicle.speed < 0 && !template.turnInPlace()) factor = -factor; // steering reverses when backing up
            vehicle.yaw += steer * template.turnRate() * factor;
        }

        if (controller == null && Math.abs(vehicle.speed) < STOP_SPEED) vehicle.speed = 0.0;

        radians = Math.toRadians(vehicle.yaw);
        Vector velocity = base.getVelocity();
        velocity.setX(-Math.sin(radians) * vehicle.speed);
        velocity.setZ(Math.cos(radians) * vehicle.speed);
        base.setVelocity(velocity);
        base.setRotation((float) vehicle.yaw, 0.0f);

        vehicle.lastX = x;
        vehicle.lastZ = z;

        updateModel(vehicle);
        if (vehicle.partsReady) updateTurret(vehicle, driverOf(controller, vehicle));

        boolean moving = vehicle.speed != 0.0 || vehicle.yaw != previousYaw;
        if (moving || vehicle.wasMoving || vehicle.airTicks > 0) {
            // The base moves after this timer runs, so aim the seats where it will be at the end of the tick.
            updateSeats(vehicle, base, x + velocity.getX(), z + velocity.getZ());
        }
        vehicle.wasMoving = moving;
    }

    /** Whoever steers: the driver, otherwise the rider of a seat marked {@code drive: true}. */
    private Player findController(VehicleRuntime vehicle) {
        Player driver = occupant(vehicle.driverId, vehicle.baseId);
        if (driver != null) return driver;

        if (vehicle.driverId != null) {
            // The driver is gone without a dismount event reaching us; free the seat.
            dropRider(vehicle.driverId);
            Player gone = plugin.getServer().getPlayer(vehicle.driverId);
            if (gone != null) releaseControls(gone);
            vehicle.driverId = null;
        }

        List<VehicleTemplate.Seat> seats = vehicle.template.seats();
        for (int index = 0; index < seats.size(); index++) {
            if (!seats.get(index).drive()) continue;

            Player rider = occupant(vehicle.seatOccupants[index], vehicle.seatEntityIds[index]);
            if (rider != null) return rider;
        }
        return null;
    }

    /** The online player if they really sit on that entity, otherwise null. */
    private Player occupant(UUID playerId, UUID vehicleEntityId) {
        if (playerId == null || vehicleEntityId == null) return null;

        Player player = plugin.getServer().getPlayer(playerId);
        Entity riding = player == null ? null : player.getVehicle();
        return riding != null && riding.getUniqueId().equals(vehicleEntityId) ? player : null;
    }

    private void updateSeats(VehicleRuntime vehicle, Entity base, double x, double z) {
        for (int index = 0; index < vehicle.seatOccupants.length; index++) {
            if (vehicle.seatOccupants[index] == null) continue;

            UUID carrierId = vehicle.seatEntityIds[index];
            Entity carrier = carrierId == null ? null : plugin.getServer().getEntity(carrierId);
            if (carrier == null) {
                releaseSeat(vehicle, index);
                continue;
            }

            Location target = seatLocation(base.getWorld(), x, base.getY(), z, vehicle.yaw, vehicle.template.seats().get(index));
            carrier.teleport(target, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
    }

    /** World position of the carrier for a seat: rider's feet at {@code offset}, rotated with the heading. */
    private Location seatLocation(World world, double x, double y, double z, double yawDegrees, VehicleTemplate.Seat seat) {
        double radians = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double rightX = -Math.cos(radians);
        double rightZ = -Math.sin(radians);

        Vector3f offset = seat.offset();
        return new Location(world,
                x + offset.x * rightX + offset.z * forwardX,
                y + offset.y + seatLift,
                z + offset.x * rightZ + offset.z * forwardZ,
                (float) yawDegrees, 0.0f);
    }

    /** Only the driver aims the cannon; a rider of a "drive" seat steers the hull but does not. */
    private Player driverOf(Player controller, VehicleRuntime vehicle) {
        return controller != null && controller.getUniqueId().equals(vehicle.driverId) ? controller : null;
    }

    // ---------------------------------------------------------------- turret and cannon

    /** Measures where the seat attach point is, then shows and places the turret and the gun. */
    private void calibrateParts(UUID baseId) {
        VehicleRuntime vehicle = vehicles.get(baseId);
        if (vehicle == null) return;

        Entity base = plugin.getServer().getEntity(baseId);
        Entity model = plugin.getServer().getEntity(vehicle.displayId);
        if (base == null || model == null) return;

        // The display only reaches the seat attach point once the base has ticked; right after a chunk or the
        // server loads that can take a while, and a height of 0 would leave the whole model floating.
        double measured = model.getY() - base.getY();
        if (measured < MIN_ATTACH_HEIGHT || measured > MAX_ATTACH_HEIGHT) {
            schedulerManager.runLater(() -> calibrateParts(baseId), CALIBRATE_RETRY_TICKS);
            return;
        }
        vehicle.attachHeight = measured;
        vehicle.partsReady = true;
        ((ItemDisplay) model).setViewRange(vehicle.template.viewRange());

        for (UUID id : new UUID[]{vehicle.turretId, vehicle.gunId}) {
            if (id != null && plugin.getServer().getEntity(id) instanceof ItemDisplay display) display.setViewRange(vehicle.template.viewRange());
        }
        refreshParts(vehicle, false);
        ((ItemDisplay) model).setTransformation(vehicle.template.transformation(vehicle.yaw, vehicle.attachHeight));
    }

    /** Turns the turret and the gun towards where the driver looks, at the speeds the template allows. */
    private void updateTurret(VehicleRuntime vehicle, Player driver) {
        VehicleTemplate.Turret turret = vehicle.template.turret();
        VehicleTemplate.Gun gun = vehicle.template.gun();

        if (driver != null && turret != null) {
            double wantedYaw = driver.getYaw();
            double wantedElevation = -driver.getPitch();
            Entity base = vehicle.sighted ? plugin.getServer().getEntity(vehicle.baseId) : null;
            if (base != null && gun != null) {
                double[] aim = sightSolution(vehicle, base, driver);
                wantedYaw = aim[0];
                wantedElevation = aim[1];
            }

            double delta = wrapDegrees(wantedYaw - vehicle.turretYaw);
            vehicle.turretYaw += clamp(delta, -turret.rotationSpeed(), turret.rotationSpeed());

            if (gun != null) {
                double wanted = clamp(wantedElevation, -gun.depression(), gun.elevation());
                vehicle.gunElevation += clamp(wanted - vehicle.gunElevation, -gun.rotationSpeed(), gun.rotationSpeed());

                if (vehicle.sighted) {
                    vehicle.outOfElevation = Math.abs(wanted - wantedElevation) > PART_EPSILON;
                    boolean aligned = !vehicle.outOfElevation && Math.abs(wrapDegrees(wantedYaw - vehicle.turretYaw)) <= PART_EPSILON
                            && Math.abs(wanted - vehicle.gunElevation) <= PART_EPSILON;
                    if (aligned && !vehicle.aligned) driver.playSound(driver.getLocation(), Sound.BLOCK_TRIPWIRE_CLICK_ON, 0.6f, 1.8f);
                    vehicle.aligned = aligned;
                }
            }
        }

        boolean changed = Math.abs(vehicle.turretYaw - vehicle.shownTurretYaw) > PART_EPSILON
                || Math.abs(vehicle.gunElevation - vehicle.shownGunElevation) > PART_EPSILON
                || Math.abs(vehicle.yaw - vehicle.shownHullYaw) > PART_EPSILON;
        if (changed) refreshParts(vehicle, true);
    }

    /**
     * Turret yaw and gun elevation that make the shell hit what is under the driver's crosshair,
     * allowing for the eye sitting above the gun and for the shell dropping.
     */
    private double[] sightSolution(VehicleRuntime vehicle, Entity base, Player driver) {
        VehicleTemplate.Cannon cannon = vehicle.template.cannon();
        Location eye = driver.getEyeLocation();
        double range = measureRange(vehicle, base, driver, eye, cannon.maxDistance());
        Vector target = eye.toVector().add(eye.getDirection().multiply(range));

        Vector3f turretPivot = VehicleGeometry.turretPivot(vehicle.template, vehicle.yaw);
        Vector3f gunOffset = vehicle.template.gun().part().offset();
        double dx = target.getX() - (base.getX() + turretPivot.x);
        double dz = target.getZ() - (base.getZ() + turretPivot.z);
        double distance = Math.sqrt(dx * dx + dz * dz);
        double height = target.getY() - (base.getY() + turretPivot.y + gunOffset.y);
        double speed = cannon.rocket().speed();

        double elevation = Math.atan2(height, Math.max(1.0, distance - gunOffset.z));
        for (int i = 0; i < 5; i++) {
            double flat = Math.max(1.0, distance - gunOffset.z - cannon.muzzleDistance() * Math.cos(elevation));
            double ticks = flat / (speed * Math.max(0.2, Math.cos(elevation)));
            double drop = cannon.rocket().gravity() * ticks * (ticks + 1) / 2.0; // gravity is applied before each move
            elevation = Math.atan2(height - cannon.muzzleDistance() * Math.sin(elevation) + drop, flat);
        }
        return new double[]{Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(elevation)};
    }

    /** Distance to whatever is under the crosshair: a block, a creature or another vehicle. */
    private double measureRange(VehicleRuntime vehicle, Entity base, Player driver, Location eye, double maxDistance) {
        Vector direction = eye.getDirection();
        RayTraceResult hit = base.getWorld().rayTrace(eye, direction, maxDistance, org.bukkit.FluidCollisionMode.NEVER, true, 0.0,
                entity -> entity instanceof LivingEntity && entity != driver && entity != base
                        && !vehicle.baseId.equals(riders.get(entity.getUniqueId())));
        double distance = hit == null ? maxDistance : hit.getHitPosition().distance(eye.toVector());

        VehicleTargets.Hit other = rayTrace(base.getWorld(), eye.toVector(), direction, distance, driver.getUniqueId(), vehicle.baseId);
        if (other != null) distance = Math.min(distance, other.distance());
        return Math.max(6.0, distance);
    }

    /** Sends the turret and gun transformations (the hull turning also moves their pivots). */
    private void refreshParts(VehicleRuntime vehicle, boolean smooth) {
        VehicleTemplate template = vehicle.template;
        int duration = smooth ? MODEL_INTERPOLATION_TICKS : 0;

        if (vehicle.turretId != null && plugin.getServer().getEntity(vehicle.turretId) instanceof ItemDisplay display) {
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(duration);
            display.setTransformation(VehicleGeometry.turret(template, vehicle.yaw, vehicle.turretYaw, vehicle.attachHeight));
        }
        if (vehicle.gunId != null && plugin.getServer().getEntity(vehicle.gunId) instanceof ItemDisplay display) {
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(duration);
            display.setTransformation(VehicleGeometry.gun(template, vehicle.yaw, vehicle.turretYaw, vehicle.gunElevation, vehicle.attachHeight));
        }

        vehicle.shownTurretYaw = vehicle.turretYaw;
        vehicle.shownGunElevation = vehicle.gunElevation;
        vehicle.shownHullYaw = vehicle.yaw;
    }

    /** True if this player drives a vehicle that has a cannon (their normal weapon must not react then). */
    public boolean hasCannonControl(Player player) {
        VehicleRuntime vehicle = ridden(player);
        return vehicle != null && vehicle.template.cannon() != null && player.getUniqueId().equals(vehicle.driverId);
    }

    private VehicleRuntime ridden(Player player) {
        UUID baseId = riders.get(player.getUniqueId());
        return baseId == null ? null : vehicles.get(baseId);
    }

    /**
     * A click with the control hotbar. On the Fire control the right button fires and the left button raises or
     * lowers the gun sight; on the other controls either button uses them.
     */
    public void activate(Player player, boolean rightClick) {
        if (!hasCannonControl(player)) return;

        VehicleHotbar.Control control = hotbar.held(player);
        if (control == null) return;

        long now = System.currentTimeMillis();
        Long last = lastAction.get(player.getUniqueId());
        if (last != null && now - last < ACTION_GAP_MILLIS) return; // one click can arrive as two events
        lastAction.put(player.getUniqueId(), now);

        switch (control) {
            case FIRE -> {
                if (rightClick) fire(player, ridden(player), now);
                else toggleSight(player, ridden(player), now);
            }
            case STORAGE -> openStorage(player, ridden(player).baseId);
            default -> { }
        }
    }

    /** The F key reloads, so the gunner does not have to leave the sight. */
    public void reload(Player player) {
        if (hasCannonControl(player)) reload(player, ridden(player), System.currentTimeMillis());
    }

    public boolean isSighting(Player player) {
        return hasCannonControl(player) && ridden(player).sighted;
    }

    private void toggleSight(Player player, VehicleRuntime vehicle, long now) {
        if (vehicle.sighted) {
            vehicle.sighted = false;
            scopeService.unzoom(player);
        } else {
            VehicleTemplate.Sight sight = vehicle.template.cannon().sight();
            vehicle.sighted = true;
            vehicle.aligned = false;
            scopeService.zoom(player, sight.zoomLevel(), sight.overlay());
        }
        showStatus(player, vehicle, now);
    }

    /** Lowers the sight and gives the hotbar back. */
    private void releaseControls(Player player) {
        VehicleRuntime sighting = null;
        for (VehicleRuntime vehicle : vehicles.values()) {
            if (vehicle.sighted && player.getUniqueId().equals(vehicle.driverId)) sighting = vehicle;
        }
        if (sighting != null) {
            sighting.sighted = false;
            scopeService.unzoom(player);
        }
        hotbar.restore(player);
    }

    /** Swallows the arm swing that follows a dropped item. */
    public void ignoreNextClick(Player player) {
        lastAction.put(player.getUniqueId(), System.currentTimeMillis());
    }

    private void fire(Player player, VehicleRuntime vehicle, long now) {
        VehicleTemplate.Cannon cannon = vehicle.template.cannon();
        Entity base = plugin.getServer().getEntity(vehicle.baseId);
        if (base == null || !vehicle.partsReady || vehicle.reloadUntil > 0 || now < vehicle.cooldownUntil) return;

        if (vehicle.loaded <= 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 1.0f, 1.0f);
            showStatus(player, vehicle, now);
            return;
        }

        Vector3f pivot = VehicleGeometry.gunPivot(vehicle.template, vehicle.yaw, vehicle.turretYaw);
        Vector3f direction = VehicleGeometry.barrelDirection(vehicle.turretYaw, vehicle.gunElevation);
        Location muzzle = new Location(base.getWorld(),
                base.getX() + pivot.x + direction.x * cannon.muzzleDistance(),
                base.getY() + pivot.y + direction.y * cannon.muzzleDistance(),
                base.getZ() + pivot.z + direction.z * cannon.muzzleDistance());

        boolean launched = rocketService.launch(player.getUniqueId(), muzzle, cannon.rocket(), cannon.maxDistance(),
                new Vector(direction.x, direction.y, direction.z), vehicle.baseId);
        if (!launched) return;

        vehicle.loaded--;
        saveState(vehicle, base);
        vehicle.cooldownUntil = now + cannon.cooldownMillis();
        muzzle.getWorld().playSound(muzzle, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.6f);
        muzzle.getWorld().spawnParticle(Particle.EXPLOSION, muzzle, 1);
        muzzle.getWorld().spawnParticle(Particle.LARGE_SMOKE, muzzle, 8, 0.15, 0.15, 0.15, 0.02);
        showStatus(player, vehicle, now);
    }

    private void reload(Player player, VehicleRuntime vehicle, long now) {
        VehicleTemplate.Cannon cannon = vehicle.template.cannon();
        if (vehicle.reloadUntil > 0 || vehicle.loaded >= cannon.magazineSize()) return;

        if (cannon.ammoItem() != null && takeAmmo(vehicle, player, cannon.ammoItem(), 0) == 0) {
            player.sendMessage("No shells in the vehicle storage or your inventory.");
            return;
        }

        vehicle.reloadUntil = now + cannon.reloadMillis();
        player.playSound(player.getLocation(), Sound.BLOCK_PISTON_CONTRACT, 1.0f, 0.7f);
        showStatus(player, vehicle, now);
    }

    private void finishReload(Player driver, VehicleRuntime vehicle) {
        VehicleTemplate.Cannon cannon = vehicle.template.cannon();
        vehicle.reloadUntil = 0;

        int need = cannon.magazineSize() - vehicle.loaded;
        if (cannon.ammoItem() != null) need = takeAmmo(vehicle, driver, cannon.ammoItem(), need);
        vehicle.loaded += need;
        saveState(vehicle);
        driver.playSound(driver.getLocation(), Sound.BLOCK_PISTON_EXTEND, 1.0f, 0.9f);
    }

    /** Takes up to {@code wanted} shells and returns how many; with 0, returns how many there are. */
    private int takeAmmo(VehicleRuntime vehicle, Player player, String itemId, int wanted) {
        List<ItemStack> stacks = new ArrayList<>();
        if (vehicle.storage != null) stacks.addAll(java.util.Arrays.asList(vehicle.storage.getContents()));
        stacks.addAll(java.util.Arrays.asList(player.getInventory().getStorageContents()));

        int total = 0;
        for (ItemStack item : stacks) {
            if (item == null || item.isEmpty() || !itemResolver.matches(item, itemId)) continue;

            int amount = wanted == 0 ? item.getAmount() : Math.min(wanted - total, item.getAmount());
            if (wanted != 0) item.setAmount(item.getAmount() - amount); // the arrays hold the live stacks
            total += amount;
            if (wanted != 0 && total >= wanted) break;
        }
        if (wanted != 0) saveStorage(vehicle.baseId);
        return total;
    }

    private void showStatus(Player player, VehicleRuntime vehicle, long now) {
        VehicleTemplate.Cannon cannon = vehicle.template.cannon();
        Component line = Component.text(String.format(Locale.ROOT, "HP %d/%d", (int) Math.ceil(Math.max(0.0, vehicle.health)),
                (int) vehicle.template.durability().health()), vehicle.isSmoking() ? NamedTextColor.RED : NamedTextColor.GREEN);

        if (cannon != null && player.getUniqueId().equals(vehicle.driverId)) {
            String ammo = vehicle.reloadUntil > 0
                    ? String.format(Locale.ROOT, "Reloading %.1fs", Math.max(0, vehicle.reloadUntil - now) / 1000.0)
                    : "Shells " + vehicle.loaded + "/" + cannon.magazineSize();
            line = line.append(Component.text("   " + ammo, NamedTextColor.GOLD));

            if (vehicle.sighted) {
                String state = vehicle.outOfElevation ? "Out of elevation" : vehicle.aligned ? "GUN ALIGNED" : "Aligning...";
                NamedTextColor color = vehicle.outOfElevation ? NamedTextColor.RED : vehicle.aligned ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
                line = line.append(Component.text("   " + state, color));
            }
        }
        player.sendActionBar(line);
    }

    /** Reload progress, the status line and damage smoke, once per tick of an active vehicle. */
    private void tickStatus(VehicleRuntime vehicle, Entity base) {
        long now = System.currentTimeMillis();
        Player driver = occupant(vehicle.driverId, vehicle.baseId);

        if (vehicle.reloadUntil > 0) {
            if (driver == null) vehicle.reloadUntil = 0;
            else if (now >= vehicle.reloadUntil) finishReload(driver, vehicle);
        }

        vehicle.ticks++;
        if (vehicle.ticks % 20 == 0) saveState(vehicle, base);
        if (driver != null && vehicle.ticks % STATUS_PERIOD_TICKS == 0) showStatus(driver, vehicle, now);
        if (vehicle.isSmoking() && vehicle.ticks % 4 == 0) {
            base.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, base.getLocation().add(0.0, 1.5, 0.0), 2, 0.6, 0.2, 0.6, 0.01);
        }
    }

    // ---------------------------------------------------------------- damage

    boolean isProtectedRider(Entity entity) {
        if (!(entity instanceof Player player)) return false;
        VehicleRuntime vehicle = ridden(player);
        return vehicle != null && vehicle.template.durability().protectRiders();
    }

    VehicleTargets.Hit rayTrace(World world, Vector from, Vector direction, double length, UUID shooterId, UUID ignoredId) {
        UUID ownVehicle = shooterId == null ? null : riders.get(shooterId);
        Vector unit = direction.clone().normalize();
        VehicleTargets.Hit best = null;

        for (VehicleRuntime vehicle : vehicles.values()) {
            if (vehicle.destroyed || vehicle.baseId.equals(ownVehicle) || vehicle.baseId.equals(ignoredId)) continue;
            Entity base = plugin.getServer().getEntity(vehicle.baseId);
            if (base == null || !base.getWorld().equals(world)) continue;

            Vector start = toLocal(vehicle, from.clone().subtract(base.getLocation().toVector()));
            Vector heading = toLocal(vehicle, unit.clone());
            for (BoundingBox box : vehicle.template.durability().hitboxes()) {
                double distance;
                if (box.contains(start)) {
                    distance = 0.0;
                } else {
                    RayTraceResult result = box.rayTrace(start, heading, length);
                    if (result == null) continue;
                    distance = result.getHitPosition().distance(start);
                }
                if (best == null || distance < best.distance()) {
                    best = new VehicleTargets.Hit(vehicle.baseId, from.clone().add(unit.clone().multiply(distance)), distance);
                }
            }
        }
        return best;
    }

    void explode(Location origin, double radius, double damage, boolean reduceWithDistance) {
        for (VehicleRuntime vehicle : new ArrayList<>(vehicles.values())) {
            Entity base = plugin.getServer().getEntity(vehicle.baseId);
            if (base == null || !base.getWorld().equals(origin.getWorld())) continue;

            Vector point = toLocal(vehicle, origin.toVector().subtract(base.getLocation().toVector()));
            double nearest = Double.MAX_VALUE;
            for (BoundingBox box : vehicle.template.durability().hitboxes()) {
                Vector closest = new Vector(clamp(point.getX(), box.getMinX(), box.getMaxX()),
                        clamp(point.getY(), box.getMinY(), box.getMaxY()),
                        clamp(point.getZ(), box.getMinZ(), box.getMaxZ()));
                nearest = Math.min(nearest, closest.distance(point));
            }
            if (nearest > radius) continue;

            damage(vehicle.baseId, DamageKind.EXPLOSION, reduceWithDistance ? damage * Math.max(0.0, 1.0 - nearest / radius) : damage);
        }
    }

    /** World vector (relative to the vehicle origin) into the vehicle's frame: x right, y up, z forward. */
    private Vector toLocal(VehicleRuntime vehicle, Vector world) {
        double radians = Math.toRadians(vehicle.yaw);
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        return new Vector(world.getX() * -cos + world.getZ() * -sin, world.getY(), world.getX() * -sin + world.getZ() * cos);
    }

    void damage(UUID vehicleId, DamageKind kind, double amount) {
        VehicleRuntime vehicle = vehicles.get(vehicleId);
        if (vehicle == null || vehicle.destroyed) return;

        double dealt = amount * vehicle.template.durability().multipliers().get(kind);
        if (dealt <= 0.0) return;

        vehicle.health -= dealt;
        saveState(vehicle);
        if (vehicle.health <= 0.0) {
            vehicle.destroyed = true;
            // Next tick: this can run inside a damage event or while vehicles are being iterated.
            schedulerManager.runSync(() -> destroy(vehicleId));
            return;
        }

        Player driver = occupant(vehicle.driverId, vehicle.baseId);
        if (driver != null) showStatus(driver, vehicle, System.currentTimeMillis());
        if (vehicle.isSmoking()) ensureTimer();
    }

    private void destroy(UUID vehicleId) {
        VehicleRuntime vehicle = vehicles.get(vehicleId);
        if (vehicle == null) return;

        List<Player> aboard = new ArrayList<>();
        riders.forEach((playerId, baseId) -> {
            Player player = baseId.equals(vehicleId) ? plugin.getServer().getPlayer(playerId) : null;
            if (player != null) aboard.add(player);
        });
        Entity base = plugin.getServer().getEntity(vehicleId);
        Location at = base == null ? null : base.getLocation().add(0.0, 1.0, 0.0);

        remove(vehicle);

        if (at != null) {
            at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
            at.getWorld().spawnParticle(Particle.LARGE_SMOKE, at, 60, 1.5, 0.8, 1.5, 0.05);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 4.0f, 0.7f);
        }
        double riderDamage = vehicle.template.durability().destroyRiderDamage();
        if (riderDamage > 0) aboard.forEach(player -> player.damage(riderDamage,
                org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.EXPLOSION).build()));
    }

    private static double wrapDegrees(double degrees) {
        return ((degrees + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private double nextSpeed(VehicleTemplate template, double speed, float throttle, boolean handbrake) {
        double target;
        double rate;

        if (handbrake) {
            target = 0.0;
            rate = template.brake();
        } else if (throttle > 0) {
            target = template.maxSpeed();
            rate = speed < 0 ? template.brake() : template.acceleration();
        } else if (throttle < 0) {
            target = -template.reverseSpeed();
            rate = speed > 0 ? template.brake() : template.acceleration();
        } else {
            target = 0.0;
            rate = template.drag();
        }

        if (speed < target) return Math.min(speed + rate, target);
        return Math.max(speed - rate, target);
    }

    /** Turns the model with the heading; one small metadata packet, only when the heading really changed. */
    private void updateModel(VehicleRuntime vehicle) {
        if (Math.abs(vehicle.yaw - vehicle.shownYaw) < MODEL_YAW_EPSILON) return;
        if (!(plugin.getServer().getEntity(vehicle.displayId) instanceof ItemDisplay display)) return;

        display.setInterpolationDelay(0);
        display.setInterpolationDuration(MODEL_INTERPOLATION_TICKS);
        display.setTransformation(vehicle.template.transformation(vehicle.yaw, vehicle.attachHeight));
        vehicle.shownYaw = vehicle.yaw;
    }
}
