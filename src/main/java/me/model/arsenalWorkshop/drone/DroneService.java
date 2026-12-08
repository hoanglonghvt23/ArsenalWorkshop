package me.model.arsenalWorkshop.drone;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.vehicle.VehicleHotbar;
import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.weapon.service.GunHitTracker;
import me.model.arsenalWorkshop.weapon.service.WeaponScopeService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The recon drone. The pilot rides a small invisible mob (the drone: no gravity, the plugin sets its velocity),
 * shrunk so the camera sits at the drone, and hidden from everybody else. Where they stood stays a marker armor
 * stand with their head and armor (looks only) plus an invisible husk that takes the hits, because armor stands
 * ignore the magic damage bullets deal. Nothing of a flight is persistent except the return position in the
 * pilot's data, so a crash cannot leave them up in the air.
 */
public final class DroneService {
    public enum End { RECALL, BATTERY, SIGNAL, HURT, DESTROYED, DETONATED, SILENT }

    private static final double PILOT_SCALE = 0.25;
    private static final double ACCELERATION = 0.35;
    private static final float LEVEL_PITCH = 12.0f;
    private static final double BASE_SCALE = 1.5;
    private static final double RANGE_FINDER = 120.0;
    private static final long CLICK_GAP_MILLIS = 250L;
    /** How close (blocks) an FPV drone has to pass a creature to hit it. */
    private static final double HIT_RADIUS = 0.35;

    private static final EquipmentSlot[] GEAR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFF_HAND};

    private static final class Flight {
        private DroneSettings drone;
        private UUID droneId;
        private UUID displayId;
        /** The copy of the model only the pilot sees, behind the camera. */
        private UUID viewId;
        private boolean wasInvisible;
        private UUID standId;
        private UUID bodyId;
        private Location home;
        private int itemSlot;
        private double health;
        private int ticks;
        private long lastClick;
        private boolean zoomed;
        private boolean night;
        private PotionEffect previousNight;
        /** FPV: where the drone was and how fast it was told to go last tick, to notice that it ran into something. */
        private Location last;
        private double commanded;
        private Location blast;
    }

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver itemResolver;
    private final VehicleHotbar hotbar;
    private final WeaponScopeService scopeService;
    private final GunHitTracker gunHitTracker;
    /** drone id -> settings, in file order. */
    private final Map<String, DroneSettings> drones;
    private final ExplosiveRegistry explosives;
    private final ExplosiveDetonationProcessor detonationProcessor;
    private final VehicleTargets vehicles;
    private final NamespacedKey itemKey;
    private final NamespacedKey returnKey;
    private final NamespacedKey scaleKey;
    private final NamespacedKey gearKey;

    /** pilot id -> flight. */
    private final Map<UUID, Flight> flights = new HashMap<>();
    /** pilot id -> time (millis) the next launch is allowed. */
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private BukkitTask task;

    public DroneService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver itemResolver, VehicleHotbar hotbar,
                        WeaponScopeService scopeService, GunHitTracker gunHitTracker, Map<String, DroneSettings> drones,
                        ExplosiveRegistry explosives, ExplosiveDetonationProcessor detonationProcessor, VehicleTargets vehicles) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.hotbar = Objects.requireNonNull(hotbar, "hotbar");
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService");
        this.gunHitTracker = Objects.requireNonNull(gunHitTracker, "gunHitTracker");
        this.drones = Objects.requireNonNull(drones, "drones");
        this.explosives = Objects.requireNonNull(explosives, "explosives");
        this.detonationProcessor = Objects.requireNonNull(detonationProcessor, "detonationProcessor");
        this.vehicles = Objects.requireNonNull(vehicles, "vehicles");
        this.itemKey = new NamespacedKey(plugin, "drone_id");
        this.returnKey = new NamespacedKey(plugin, "drone_return");
        this.scaleKey = new NamespacedKey(plugin, "drone_pilot_scale");
        this.gearKey = new NamespacedKey(plugin, "drone_gear");
    }

    public List<String> ids() {
        return List.copyOf(drones.keySet());
    }

    /** Gives a drone item; a null id means the first drone of the file. */
    public void give(Player player, String id) {
        String wanted = id != null ? id : drones.keySet().stream().findFirst().orElse(null);
        DroneSettings drone = wanted == null ? null : drones.get(wanted);
        if (drone == null) {
            player.sendMessage("Unknown drone: " + wanted);
            return;
        }

        ItemStack item = itemResolver.create(drone.model(), 1);
        item.editMeta(meta -> {
            meta.displayName(Component.text(drone.displayName(), NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(Component.text("Right click to launch", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, drone.id());
        });
        player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    public boolean isDroneItem(ItemStack item) {
        return droneIdOf(item) != null;
    }

    private String droneIdOf(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    public boolean isFlying(Player player) {
        return flights.containsKey(player.getUniqueId());
    }

    /** The pilot flying this drone, or null. */
    UUID pilotOfDrone(Entity entity) {
        for (Map.Entry<UUID, Flight> entry : flights.entrySet()) {
            if (entry.getValue().droneId.equals(entity.getUniqueId())) return entry.getKey();
        }
        return null;
    }

    /** The pilot whose left-behind body (or its armor stand) this is, or null. */
    UUID pilotOfBody(Entity entity) {
        UUID id = entity.getUniqueId();
        for (Map.Entry<UUID, Flight> entry : flights.entrySet()) {
            if (entry.getValue().bodyId.equals(id) || entry.getValue().standId.equals(id)) return entry.getKey();
        }
        return null;
    }

    /** For bullets: the hit body wears what the armor stand shows. Null for every other entity. */
    public EntityEquipment equipmentOf(LivingEntity entity) {
        for (Flight flight : flights.values()) {
            if (!flight.bodyId.equals(entity.getUniqueId())) continue;
            return plugin.getServer().getEntity(flight.standId) instanceof ArmorStand stand ? stand.getEquipment() : null;
        }
        return null;
    }

    // ---------------------------------------------------------------- launch

    public void launch(Player player) {
        if (isFlying(player) || hotbar.isActive(player)) return;
        if (player.isInsideVehicle() || player.isGliding() || player.getPose() == Pose.SWIMMING || !player.isOnGround()) {
            player.sendActionBar(Component.text("Stand on the ground to launch the drone.", NamedTextColor.RED));
            return;
        }
        long wait = cooldowns.getOrDefault(player.getUniqueId(), 0L) - System.currentTimeMillis();
        if (wait > 0) {
            player.sendActionBar(Component.text("Drone recharging: " + (wait / 1000 + 1) + "s", NamedTextColor.RED));
            return;
        }

        DroneSettings settings = drones.get(droneIdOf(player.getInventory().getItemInMainHand()));
        if (settings == null) {
            player.sendActionBar(Component.text("This drone type no longer exists.", NamedTextColor.RED));
            return;
        }

        Location home = player.getLocation();
        World world = home.getWorld();
        Location droneAt = home.clone().add(0.0, 1.5, 0.0);
        if (!droneAt.getBlock().isPassable()) droneAt = home.clone().add(0.0, 0.2, 0.0);
        Location spawnAt = droneAt;

        Flight flight = new Flight();
        flight.drone = settings;
        flight.home = home;
        flight.itemSlot = player.getInventory().getHeldItemSlot();
        flight.health = settings.health();

        Entity drone = world.spawnEntity(spawnAt, EntityType.SILVERFISH, CreatureSpawnEvent.SpawnReason.CUSTOM, entity -> {
            LivingEntity living = (LivingEntity) entity;
            configureDummy(living);
            living.setGravity(false);
            AttributeInstance scale = living.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(BASE_SCALE);
        });
        // The stand copies the equipment now, while the hotbar is still the player's own.
        ArmorStand stand = world.spawn(home, ArmorStand.class, entity -> configureStand(entity, player));
        Entity body = world.spawnEntity(home, EntityType.HUSK, CreatureSpawnEvent.SpawnReason.CUSTOM, entity -> {
            Husk husk = (Husk) entity;
            configureDummy(husk);
            husk.setAdult();
            husk.getEquipment().clear();
        });
        ItemDisplay display = world.spawn(new Location(world, spawnAt.getX(), spawnAt.getY(), spawnAt.getZ()), ItemDisplay.class, entity -> configureDisplay(entity, settings, 0.0f));
        ItemDisplay view = world.spawn(display.getLocation(), ItemDisplay.class, entity -> {
            configureDisplay(entity, settings, settings.pilotViewBehind());
            entity.setVisibleByDefault(false);
        });
        flight.viewId = view.getUniqueId();
        flight.droneId = drone.getUniqueId();
        flight.standId = stand.getUniqueId();
        flight.bodyId = body.getUniqueId();
        flight.displayId = display.getUniqueId();

        shrink(player, true);
        if (!drone.isValid() || !body.isValid() || !drone.addPassenger(player) || !drone.addPassenger(display) || !drone.addPassenger(view)) {
            player.leaveVehicle();
            shrink(player, false);
            removeEntities(flight);
            player.sendActionBar(Component.text("The drone cannot be launched here.", NamedTextColor.RED));
            return;
        }

        player.getPersistentDataContainer().set(returnKey, PersistentDataType.STRING, String.format(Locale.ROOT, "%s;%f;%f;%f;%f;%f",
                world.getUID(), home.getX(), home.getY(), home.getZ(), home.getYaw(), home.getPitch()));
        world.addPluginChunkTicket(home.getBlockX() >> 4, home.getBlockZ() >> 4, plugin);
        hotbar.takeDrone(player, settings.warhead() != null);
        takeGear(player);
        flight.wasInvisible = player.isInvisible();
        player.setInvisible(true);
        flights.put(player.getUniqueId(), flight);

        player.hideEntity(plugin, display); // it would fill the camera
        player.showEntity(plugin, view);
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (!other.equals(player)) other.hidePlayer(plugin, player);
        }
        if (task == null) task = schedulerManager.runTimer(this::tick, 1L, 1L);
    }

    private void configureDummy(LivingEntity entity) {
        entity.setInvisible(true);
        entity.setSilent(true);
        entity.setPersistent(false);
        entity.setRemoveWhenFarAway(false);
        entity.setCollidable(false);
        entity.setCanPickupItems(false);
        if (entity instanceof Mob mob) mob.setAware(false);
    }

    private void configureStand(ArmorStand stand, Player player) {
        stand.setMarker(true); // no hitbox of its own: hits reach the husk inside it
        stand.setGravity(false);
        stand.setPersistent(false);
        stand.setInvulnerable(true);
        stand.setArms(true);
        stand.setBasePlate(false);
        stand.customName(Component.text(player.getName()));
        stand.setCustomNameVisible(true);

        EntityEquipment worn = player.getEquipment();
        EntityEquipment shown = stand.getEquipment();
        ItemStack helmet = worn.getHelmet();
        if (helmet == null || helmet.isEmpty()) {
            helmet = new ItemStack(Material.PLAYER_HEAD);
            helmet.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(player.getPlayerProfile()));
        }
        shown.setHelmet(helmet);
        shown.setChestplate(worn.getChestplate());
        shown.setLeggings(worn.getLeggings());
        shown.setBoots(worn.getBoots());
        shown.setItemInMainHand(worn.getItemInMainHand());
    }

    /** Worn armor and the off hand would still show on an invisible player, so they are put aside for the flight. */
    private void takeGear(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] gear = {inventory.getHelmet(), inventory.getChestplate(), inventory.getLeggings(), inventory.getBoots(), inventory.getItemInOffHand()};
        for (int index = 0; index < gear.length; index++) gear[index] = gear[index] == null ? ItemStack.empty() : gear[index].clone();
        player.getPersistentDataContainer().set(gearKey, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(gear));

        for (EquipmentSlot slot : GEAR_SLOTS) inventory.setItem(slot, null);
    }

    private void giveGear(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] gear = removeGear(player);
        for (int index = 0; index < gear.length; index++) {
            if (gear[index] == null || gear[index].isEmpty()) continue;

            ItemStack current = inventory.getItem(GEAR_SLOTS[index]);
            if (current.isEmpty()) inventory.setItem(GEAR_SLOTS[index], gear[index]);
            else inventory.addItem(gear[index]).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    private ItemStack[] removeGear(Player player) {
        byte[] bytes = player.getPersistentDataContainer().get(gearKey, PersistentDataType.BYTE_ARRAY);
        if (bytes == null) return new ItemStack[0];
        player.getPersistentDataContainer().remove(gearKey);
        return ItemStack.deserializeItemsFromBytes(bytes);
    }

    /** Death without keepInventory: the armor put aside drops with the rest. */
    void dropGear(Player player, List<ItemStack> drops) {
        for (ItemStack item : removeGear(player)) {
            if (item != null && !item.isEmpty()) drops.add(item);
        }
    }

    /** {@code behind} moves the model backwards along the heading. */
    private void configureDisplay(ItemDisplay display, DroneSettings settings, float behind) {
        display.setItemStack(itemResolver.create(settings.model(), 1));
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBillboard(Display.Billboard.FIXED);
        display.setPersistent(false);
        display.setViewRange(settings.viewRange());
        display.setTransformation(new Transformation(new Vector3f(-settings.offset().x, 0.0f, settings.offset().z - behind)
                .rotateY((float) Math.toRadians(settings.yawOffset())).add(0.0f, settings.offset().y, 0.0f),
                new Quaternionf(), new Vector3f(settings.scale()), new Quaternionf()));
    }

    private void shrink(Player player, boolean small) {
        AttributeInstance instance = player.getAttribute(Attribute.SCALE);
        if (instance == null) return;
        instance.removeModifier(scaleKey);
        if (small) instance.addTransientModifier(new AttributeModifier(scaleKey, PILOT_SCALE - 1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    // ---------------------------------------------------------------- flight

    private void tick() {
        for (UUID pilotId : new ArrayList<>(flights.keySet())) {
            Player player = plugin.getServer().getPlayer(pilotId);
            Flight flight = flights.get(pilotId);
            if (player != null && flight != null) tick(player, flight); // a quit is handled by the listener
        }
        if (flights.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick(Player player, Flight flight) {
        DroneSettings settings = flight.drone;
        Entity drone = plugin.getServer().getEntity(flight.droneId);
        if (drone == null || !drone.equals(player.getVehicle()) || plugin.getServer().getEntity(flight.bodyId) == null) {
            end(player, End.SIGNAL);
            return;
        }

        flight.ticks++;
        int batteryTicks = settings.batterySeconds() * 20;
        if (flight.ticks >= batteryTicks) {
            end(player, End.BATTERY);
            return;
        }

        Location at = drone.getLocation();
        double distance = at.getWorld().equals(flight.home.getWorld())
                ? Math.hypot(at.getX() - flight.home.getX(), at.getZ() - flight.home.getZ())
                : Double.MAX_VALUE;
        if (distance > settings.range()) {
            end(player, End.SIGNAL);
            return;
        }

        player.setRemainingAir(player.getMaximumAir()); // only the camera is under water

        Input input = player.getCurrentInput();
        double radians = Math.toRadians(player.getYaw());
        double forward = (input.isForward() ? 1 : 0) - (input.isBackward() ? 1 : 0);
        double right = (input.isRight() ? 1 : 0) - (input.isLeft() ? 1 : 0);
        // Forward follows the view, so looking up or down climbs or dives; a nearly level view stays level.
        double pitch = Math.abs(player.getPitch()) < LEVEL_PITCH ? 0.0 : Math.toRadians(player.getPitch());
        Vector wanted = new Vector(-Math.sin(radians) * Math.cos(pitch) * forward - Math.cos(radians) * right,
                -Math.sin(pitch) * forward,
                Math.cos(radians) * Math.cos(pitch) * forward - Math.sin(radians) * right);
        if (wanted.lengthSquared() > 0.0) wanted.normalize();
        wanted.setY(wanted.getY() + (input.isJump() ? 1 : 0) - (input.isSneak() ? 1 : 0));
        wanted.multiply(settings.speed());
        if (at.getY() - flight.home.getY() >= settings.maxHeight() && wanted.getY() > 0.0) wanted.setY(0.0);

        Vector velocity = drone.getVelocity();
        velocity.add(wanted.subtract(velocity).multiply(ACCELERATION));
        if (isArmed(flight)) {
            Location impact = impact(player, drone, flight, velocity);
            if (impact != null) {
                detonate(player, flight, impact);
                return;
            }
        }
        flight.last = at;
        flight.commanded = velocity.length();
        drone.setVelocity(velocity);
        drone.setRotation(player.getYaw(), 0.0f);
        for (UUID id : new UUID[]{flight.displayId, flight.viewId}) {
            Entity display = plugin.getServer().getEntity(id);
            if (display != null) display.setRotation(player.getYaw() + settings.yawOffset(), 0.0f);
        }

        if (flight.ticks % 8 == 0) at.getWorld().playSound(at, Sound.ENTITY_BEE_LOOP, 0.7f, 1.7f);
        if (flight.ticks % 5 == 0) showStatus(player, flight, drone, distance, batteryTicks);
    }

    private boolean isArmed(Flight flight) {
        return flight.drone.warhead() != null && flight.ticks > flight.drone.armTicks();
    }

    /** Where an armed drone hits something this tick, or null. */
    private Location impact(Player player, Entity drone, Flight flight, Vector velocity) {
        // Stopped well short of the commanded speed: it ran into something the ray below slipped past.
        if (flight.last != null && flight.commanded > 0.25 && flight.last.getWorld().equals(drone.getWorld())
                && flight.last.distance(drone.getLocation()) < flight.commanded * 0.4) {
            return drone.getLocation();
        }
        double speed = velocity.length();
        if (speed < 0.05) return null;

        Location from = drone.getLocation().add(0.0, drone.getHeight() / 2.0, 0.0);
        Vector direction = velocity.clone().normalize();
        double length = speed + HIT_RADIUS;
        RayTraceResult hit = from.getWorld().rayTrace(from, direction, length, FluidCollisionMode.NEVER, true, HIT_RADIUS,
                entity -> entity instanceof LivingEntity && entity != player && entity != drone
                        && !entity.getUniqueId().equals(flight.standId) && !vehicles.isShielded(entity));
        double distance = hit == null ? Double.MAX_VALUE : hit.getHitPosition().distance(from.toVector());

        VehicleTargets.Hit vehicle = vehicles.rayTrace(from.getWorld(), from.toVector(), direction, length, null, null);
        if (vehicle != null) distance = Math.min(distance, vehicle.distance());
        if (distance == Double.MAX_VALUE) return null;

        // A little short of the surface, so the blast is not inside the block.
        return from.add(direction.multiply(Math.max(0.0, distance - 0.2)));
    }

    private void detonate(Player player, Flight flight, Location at) {
        flight.blast = at;
        end(player, End.DETONATED);
    }

    /** Left click: blows up an armed FPV drone, with an empty hand or the Detonate control. */
    void trigger(Player player) {
        Flight flight = flights.get(player.getUniqueId());
        if (flight == null || !isArmed(flight)) return;
        VehicleHotbar.Control control = hotbar.held(player);
        if (control != null && control != VehicleHotbar.Control.DETONATE) return;

        Entity drone = plugin.getServer().getEntity(flight.droneId);
        if (drone != null) detonate(player, flight, drone.getLocation());
    }

    private void showStatus(Player player, Flight flight, Entity drone, double distance, int batteryTicks) {
        int battery = (int) Math.ceil(100.0 * (batteryTicks - flight.ticks) / batteryTicks);
        int signal = (int) Math.max(1, Math.round(100.0 * (1.0 - distance / flight.drone.range())));
        Location eye = player.getEyeLocation();
        RayTraceResult hit = drone.getWorld().rayTrace(eye, eye.getDirection(), RANGE_FINDER, FluidCollisionMode.NEVER, true, 0.0,
                entity -> entity != player && entity != drone && entity instanceof LivingEntity);
        String range = hit == null ? "--" : (int) hit.getHitPosition().distance(eye.toVector()) + "m";

        player.sendActionBar(Component.text("Battery " + battery + "%", battery <= 20 ? NamedTextColor.RED : NamedTextColor.GREEN)
                .append(Component.text("   Signal " + signal + "%", signal <= 20 ? NamedTextColor.RED : NamedTextColor.AQUA))
                .append(Component.text("   Alt " + (int) (drone.getY() - flight.home.getY()) + "m", NamedTextColor.WHITE))
                .append(Component.text("   HP " + (int) Math.ceil(flight.health), NamedTextColor.GOLD))
                .append(Component.text("   Target " + range, NamedTextColor.YELLOW))
                .append(flight.drone.warhead() == null ? Component.empty()
                        : isArmed(flight) ? Component.text("   ARMED", NamedTextColor.RED) : Component.text("   Arming...", NamedTextColor.GRAY)));
    }

    // ---------------------------------------------------------------- controls

    void activate(Player player) {
        Flight flight = flights.get(player.getUniqueId());
        VehicleHotbar.Control control = flight == null ? null : hotbar.held(player);
        if (control == null) return;

        long now = System.currentTimeMillis();
        if (now - flight.lastClick < CLICK_GAP_MILLIS) return;
        flight.lastClick = now;

        switch (control) {
            case ZOOM -> {
                flight.zoomed = !flight.zoomed;
                if (flight.zoomed) scopeService.zoom(player, flight.drone.zoomLevel(), null);
                else scopeService.unzoom(player);
            }
            case NIGHT_VISION -> {
                flight.night = !flight.night;
                if (flight.night) {
                    flight.previousNight = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, false, false, false));
                } else {
                    endNightVision(player, flight);
                }
            }
            case RETURN -> end(player, End.RECALL);
            default -> { }
        }
    }

    private void endNightVision(Player player, Flight flight) {
        player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        if (flight.previousNight != null) player.addPotionEffect(flight.previousNight);
    }

    // ---------------------------------------------------------------- damage

    void damageDrone(UUID pilotId, double amount) {
        Flight flight = flights.get(pilotId);
        if (flight == null || flight.health <= 0.0 || amount <= 0.0) return;

        flight.health -= amount;
        Entity drone = plugin.getServer().getEntity(flight.droneId);
        if (drone != null) drone.getWorld().playSound(drone.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.6f);
        if (flight.health > 0.0) return;

        // Next tick: this runs inside a damage event.
        schedulerManager.runSync(() -> {
            Player player = plugin.getServer().getPlayer(pilotId);
            if (player != null && flights.get(pilotId) == flight) end(player, End.DESTROYED);
        });
    }

    /** The left-behind body was hit: the pilot comes back and takes that hit. */
    void damageBody(UUID pilotId, UUID bodyId, double amount, DamageSource source) {
        GunHitTracker.GunHit gunHit = gunHitTracker.get(bodyId); // only set during this damage call
        schedulerManager.runSync(() -> {
            Player player = plugin.getServer().getPlayer(pilotId);
            if (player == null) return;
            end(player, End.HURT);
            if (gunHit != null) gunHitTracker.begin(pilotId, gunHit);
            try {
                player.damage(amount, source);
            } finally {
                if (gunHit != null) gunHitTracker.end(pilotId);
            }
        });
    }

    // ---------------------------------------------------------------- end

    void end(Player player, End reason) {
        Flight flight = flights.remove(player.getUniqueId()); // first, so the dismount event finds nothing to do
        if (flight == null) return;

        Entity drone = plugin.getServer().getEntity(flight.droneId);
        Location droneAt = drone == null ? null : drone.getLocation();

        if (flight.zoomed) scopeService.unzoom(player);
        if (flight.night) endNightVision(player, flight);
        player.leaveVehicle();
        shrink(player, false);
        removeEntities(flight);
        releaseChunk(flight.home);
        if (!player.isDead()) {
            player.teleport(flight.home);
            player.setFallDistance(0.0f);
        }
        player.getPersistentDataContainer().remove(returnKey);
        if (plugin.isEnabled()) {
            for (Player other : plugin.getServer().getOnlinePlayers()) {
                if (!other.equals(player)) other.showPlayer(plugin, player);
            }
        }
        player.setInvisible(flight.wasInvisible);
        giveGear(player);
        hotbar.restore(player);

        if (reason == End.DESTROYED || reason == End.DETONATED) {
            ItemStack item = player.getInventory().getItem(flight.itemSlot);
            if (isDroneItem(item)) item.setAmount(item.getAmount() - 1);
            if (reason == End.DESTROYED && droneAt != null) {
                droneAt.getWorld().spawnParticle(Particle.EXPLOSION, droneAt, 1);
                droneAt.getWorld().playSound(droneAt, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.6f);
            }
        }

        // After the pilot is back and the drone's own entities are gone, so the blast treats them like anybody else.
        if (reason == End.DETONATED && flight.blast != null) {
            ExplosiveTemplate warhead = explosives.get(flight.drone.warhead());
            if (warhead != null && warhead.isEnabled()) detonationProcessor.detonateAt(warhead, flight.blast, player.getUniqueId());
        }

        long batteryTicks = flight.drone.batterySeconds() * 20L;
        long recharge = flight.drone.rechargeSeconds() * 1000L * Math.min(flight.ticks, batteryTicks) / batteryTicks;
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + recharge);

        String message = switch (reason) {
            case BATTERY -> "Drone battery empty.";
            case SIGNAL -> "Drone signal lost.";
            case HURT -> "You were hit: drone link cut.";
            case DESTROYED -> "Your drone was destroyed.";
            case DETONATED -> "Drone detonated.";
            case RECALL -> "Drone returned.";
            case SILENT -> null;
        };
        if (message != null) player.sendMessage(Component.text(message, NamedTextColor.YELLOW));
    }

    private void removeEntities(Flight flight) {
        for (UUID id : new UUID[]{flight.displayId, flight.viewId, flight.droneId, flight.standId, flight.bodyId}) {
            Entity entity = id == null ? null : plugin.getServer().getEntity(id);
            if (entity != null) entity.remove();
        }
    }

    private void releaseChunk(Location home) {
        int x = home.getBlockX() >> 4;
        int z = home.getBlockZ() >> 4;
        for (Flight other : flights.values()) {
            if (other.home.getWorld().equals(home.getWorld()) && other.home.getBlockX() >> 4 == x && other.home.getBlockZ() >> 4 == z) return;
        }
        home.getWorld().removePluginChunkTicket(x, z, plugin);
    }

    /** A new player must not see the hidden pilots. */
    void hidePilotsFrom(Player viewer) {
        for (UUID pilotId : flights.keySet()) {
            Player pilot = plugin.getServer().getPlayer(pilotId);
            if (pilot != null && !pilot.equals(viewer)) viewer.hidePlayer(plugin, pilot);
        }
    }

    /** Puts back a player whose flight was cut off by a crash. */
    public void restore(Player player) {
        String saved = player.getPersistentDataContainer().get(returnKey, PersistentDataType.STRING);
        if (saved == null || isFlying(player) || player.isDead()) return;
        player.getPersistentDataContainer().remove(returnKey);

        String[] parts = saved.split(";");
        World world = plugin.getServer().getWorld(UUID.fromString(parts[0]));
        if (world != null) {
            player.teleport(new Location(world, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]),
                    Float.parseFloat(parts[4]), Float.parseFloat(parts[5])));
        }
        shrink(player, false);
        player.setInvisible(false);
        giveGear(player);
        hotbar.restore(player);
    }

    /** Plugin disable and reload. */
    public void clear() {
        for (UUID pilotId : new ArrayList<>(flights.keySet())) {
            Player player = plugin.getServer().getPlayer(pilotId);
            if (player != null) end(player, End.SILENT);
        }
        flights.values().forEach(this::removeEntities);
        flights.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
