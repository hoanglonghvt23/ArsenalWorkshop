package me.model.arsenalWorkshop.vehicle;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable vehicle definition. Speeds are stored per tick (blocks/tick, blocks/tick squared, degrees/tick) so
 * the per-tick movement code needs no conversion.
 *
 * @param baseEntity  living entity type of the invisible physics body (its size is the hitbox)
 * @param baseScale   scale attribute of the physics body
 * @param modelItem   ItemsAdder or {@code minecraft:} item id shown by the item display
 * @param modelOffset model shift relative to the seat, in the vehicle's own frame (x right, y up, z forward)
 * @param yawOffset   degrees added to the model rotation (0 for a model whose front faces north: item displays already turn it)
 */
public record VehicleTemplate(
        String id,
        String displayName,
        EntityType baseEntity,
        double baseScale,
        double stepHeight,
        String modelItem,
        Vector3f modelOffset,
        Vector3f modelScale,
        float yawOffset,
        ItemDisplay.ItemDisplayTransform modelTransform,
        float viewRange,
        double maxSpeed,
        double reverseSpeed,
        double acceleration,
        double brake,
        double drag,
        double turnRate,
        boolean turnInPlace,
        List<Seat> seats,
        Turret turret,
        Gun gun,
        Cannon cannon,
        Durability durability,
        int storageRows,
        boolean hideRiders,
        Helicopter helicopter,
        Fuel fuel
) {
    private static final double TICKS = 20.0;
    private static final int MAX_EXTRA_SEATS = 7;

    /**
     * An extra seat (the driver's seat is the base entity itself).
     *
     * @param offset where the rider's feet are, in the vehicle's frame (x right, y up, z forward)
     * @param drive  whether this seat's rider steers the vehicle while nobody sits in the driver's seat
     */
    public record Seat(Vector3f offset, boolean drive) {
    }

    /**
     * One extra model part (turret, gun) shown by its own item display.
     *
     * @param offset    pivot of the part; relative to the vehicle origin for the turret, to the turret pivot for the gun
     *                  (x right, y up, z forward in that part's own frame); the model is centred on this point and turns about it
     * @param yawOffset degrees added to the model rotation (0 when the model's front faces north)
     */
    public record Part(String item, Vector3f offset, Vector3f scale, float yawOffset, ItemDisplay.ItemDisplayTransform transform) {
    }

    /** The turret turns to follow where the driver looks, at most {@code rotationSpeed} degrees per tick. */
    public record Turret(Part part, double rotationSpeed) {
    }

    /** The gun rides on the turret and tilts between {@code -depression} and {@code +elevation} degrees. */
    public record Gun(Part part, double elevation, double depression, double rotationSpeed) {
    }

    /**
     * The main gun: a rocket-like shell fired along the barrel.
     *
     * @param muzzleDistance distance from the gun pivot to the muzzle, along the barrel
     */
    public record Cannon(RocketTemplate rocket, double maxDistance, double muzzleDistance, long reloadMillis,
                         long cooldownMillis, int magazineSize, String ammoItem, Sight sight) {
    }

    /**
     * The gunner's sight. The gun is aimed at whatever is under the crosshair.
     *
     * @param overlay camera overlay texture, or null for zoom only
     */
    public record Sight(int zoomLevel, String overlay) {
    }

    /**
     * Health, armor (a damage multiplier per kind) and hitboxes.
     *
     * @param hitboxes   boxes in the vehicle's frame (x right, y up, z forward) from the vehicle origin
     * @param smokeBelow health fraction under which the vehicle smokes
     */
    public record Durability(double health, boolean protectRiders, Map<DamageKind, Double> multipliers,
                             double smokeBelow, double destroyRiderDamage, double repairSeconds, List<BoundingBox> hitboxes) {
    }

    /**
     * Makes the vehicle fly. Speeds are blocks per tick.
     *
     * @param rotor       main rotor, spinning about the vertical axis; offset from the vehicle origin
     * @param tailRotor   tail rotor, spinning about the side axis, or null
     * @param rotorRadius reach of the main rotor, checked against blocks
     * @param spin        rotor degrees per tick at full power
     * @param spoolTicks  ticks from engine start until it can lift off
     * @param safeImpact  speed lost in a collision or landing that does no damage
     * @param crashDamage damage per block/tick above {@code safeImpact}
     */
    public record Helicopter(Part rotor, Part tailRotor, double rotorRadius, double spin, double spoolTicks,
                             double climbSpeed, double descendSpeed, double strafeSpeed,
                             double safeImpact, double crashDamage, double rotorStrikeDamage) {
    }

    /**
     * The tank of a vehicle, in ticks of running. Null on a vehicle that needs no fuel.
     *
     * @param item    item that is poured in by right clicking the vehicle
     * @param perItem ticks one item adds
     */
    public record Fuel(String item, int capacity, int perItem) {
    }

    /** With a turret or rotors, every model offset is measured from the ground. */
    public boolean groundedModel() {
        return turret != null || helicopter != null;
    }

    /** Every item id the template needs, to be checked at load. */
    public List<String> itemIds() {
        List<String> ids = new ArrayList<>();
        ids.add(modelItem);
        if (turret != null) ids.add(turret.part().item());
        if (gun != null) ids.add(gun.part().item());
        if (cannon != null && cannon.ammoItem() != null) ids.add(cannon.ammoItem());
        if (fuel != null) ids.add(fuel.item());
        if (helicopter != null) {
            ids.add(helicopter.rotor().item());
            if (helicopter.tailRotor() != null) ids.add(helicopter.tailRotor().item());
        }
        return ids;
    }

    public static VehicleTemplate parse(String id, ConfigurationSection section) {
        String where = "vehicle/vehicle.yml '" + id + "': ";

        EntityType baseEntity = parseEntityType(section.getString("base.entity", "PIG"), where);
        double baseScale = positive(section, "base.scale", 1.0, where);
        double stepHeight = nonNegative(section, "base.step_height", 1.0, where);

        String modelItem = section.getString("model.item");
        if (modelItem == null || !modelItem.contains(":")) throw new ConfigException(where + "model.item must be a namespaced item id.");

        Vector3f offset = vector(section, "model.offset", 0.0f, where);
        Vector3f scale = parseScale(section, "model.scale", where);
        float yawOffset = (float) section.getDouble("model.yaw_offset", 0.0);
        ItemDisplay.ItemDisplayTransform transform = parseTransform(section.getString("model.transform", "NONE"), where);
        float viewRange = (float) positive(section, "model.view_range", 1.0, where);

        double maxSpeed = positive(section, "movement.max_speed", 14.0, where) / TICKS;
        double reverseSpeed = positive(section, "movement.reverse_speed", 5.0, where) / TICKS;
        double acceleration = positive(section, "movement.acceleration", 6.0, where) / (TICKS * TICKS);
        double brake = positive(section, "movement.brake", 14.0, where) / (TICKS * TICKS);
        double drag = nonNegative(section, "movement.drag", 3.0, where) / (TICKS * TICKS);
        double turnRate = positive(section, "movement.turn_rate", 100.0, where) / TICKS;
        boolean turnInPlace = section.getBoolean("movement.turn_in_place", false);

        List<Seat> seats = parseSeats(section, where);

        Turret turret = parseTurret(section, where);
        Gun gun = parseGun(section, where);
        if (gun != null && turret == null) throw new ConfigException(where + "a gun needs a turret to ride on.");
        Cannon cannon = parseCannon(section, where);
        if (cannon != null && gun == null && !section.isConfigurationSection("helicopter")) {
            throw new ConfigException(where + "a cannon needs a gun.");
        }

        return new VehicleTemplate(id, section.getString("display_name", id), baseEntity, baseScale, stepHeight,
                modelItem, offset, scale, yawOffset, transform, viewRange,
                maxSpeed, reverseSpeed, acceleration, brake, drag, turnRate, turnInPlace, seats, turret, gun, cannon, parseDurability(section, baseScale, where),
                Math.max(0, Math.min(6, section.getInt("storage.rows", 0))),
                section.getBoolean("hide_riders", false),
                parseHelicopter(section, where),
                parseFuel(section, where));
    }

    private static Fuel parseFuel(ConfigurationSection section, String where) {
        if (!section.isConfigurationSection("fuel")) return null;

        String item = section.getString("fuel.item");
        if (item == null || !item.contains(":")) throw new ConfigException(where + "fuel.item must be a namespaced item id.");
        return new Fuel(item,
                (int) Math.ceil(positive(section, "fuel.seconds", 600.0, where) * TICKS),
                (int) Math.ceil(positive(section, "fuel.seconds_per_item", 120.0, where) * TICKS));
    }

    private static Helicopter parseHelicopter(ConfigurationSection section, String where) {
        if (!section.isConfigurationSection("helicopter")) return null;
        if (section.isConfigurationSection("turret")) throw new ConfigException(where + "a helicopter cannot have a turret.");

        return new Helicopter(parsePart(section, "helicopter.rotor", where),
                section.isConfigurationSection("helicopter.tail_rotor") ? parsePart(section, "helicopter.tail_rotor", where) : null,
                positive(section, "helicopter.rotor_radius", 4.0, where),
                positive(section, "helicopter.rotor_spin", 55.0, where),
                positive(section, "helicopter.spool_seconds", 4.0, where) * TICKS,
                positive(section, "helicopter.climb_speed", 6.0, where) / TICKS,
                positive(section, "helicopter.descend_speed", 5.0, where) / TICKS,
                positive(section, "helicopter.strafe_speed", 6.0, where) / TICKS,
                nonNegative(section, "helicopter.safe_impact_speed", 6.0, where) / TICKS,
                nonNegative(section, "helicopter.crash_damage", 5.0, where) * TICKS,
                nonNegative(section, "helicopter.rotor_strike_damage", 4.0, where));
    }

    private static Part parsePart(ConfigurationSection section, String path, String where) {
        String item = section.getString(path + ".item");
        if (item == null || !item.contains(":")) throw new ConfigException(where + path + ".item must be a namespaced item id.");

        return new Part(item,
                vector(section, path + ".offset", 0.0f, where),
                parseScale(section, path + ".scale", where),
                (float) section.getDouble(path + ".yaw_offset", 0.0),
                parseTransform(section.getString(path + ".transform", "NONE"), where));
    }

    private static Turret parseTurret(ConfigurationSection section, String where) {
        if (!section.isConfigurationSection("turret")) return null;
        return new Turret(parsePart(section, "turret", where), positive(section, "turret.rotation_speed", 60.0, where) / TICKS);
    }

    private static Gun parseGun(ConfigurationSection section, String where) {
        if (!section.isConfigurationSection("gun")) return null;
        return new Gun(parsePart(section, "gun", where),
                nonNegative(section, "gun.elevation", 20.0, where),
                nonNegative(section, "gun.depression", 8.0, where),
                positive(section, "gun.rotation_speed", 40.0, where) / TICKS);
    }

    private static Cannon parseCannon(ConfigurationSection section, String where) {
        if (!section.isConfigurationSection("cannon")) return null;

        String explosive = section.getString("cannon.explosive");
        if (explosive == null || explosive.isBlank()) throw new ConfigException(where + "cannon.explosive is required.");

        Particle trail = null;
        if (section.contains("cannon.trail_particle")) {
            try {
                trail = Particle.valueOf(section.getString("cannon.trail_particle", "").trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new ConfigException(where + "unknown cannon.trail_particle '" + section.getString("cannon.trail_particle") + "'.");
            }
        }

        RocketTemplate rocket = new RocketTemplate(explosive,
                positive(section, "cannon.speed", 3.0, where),
                (int) positive(section, "cannon.max_lifetime_ticks", 100, where),
                nonNegative(section, "cannon.gravity", 0.02, where),
                trail,
                (int) nonNegative(section, "cannon.trail_count", 2, where), null);

        return new Cannon(rocket,
                positive(section, "cannon.max_distance", 150.0, where),
                nonNegative(section, "cannon.muzzle_distance", 2.0, where),
                Math.round(positive(section, "cannon.reload_seconds", 3.0, where) * 1000.0),
                Math.round(nonNegative(section, "cannon.cooldown_seconds", 0.5, where) * 1000.0),
                (int) positive(section, "cannon.magazine_size", 1, where),
                section.getString("cannon.ammo_item"),
                parseSight(section, where));
    }

    private static Sight parseSight(ConfigurationSection section, String where) {
        return new Sight((int) positive(section, "cannon.sight.zoom_level", 4, where),
                section.getString("cannon.sight.overlay", "arsenal:misc/sniper_scope"));
    }

    private static Durability parseDurability(ConfigurationSection section, double baseScale, String where) {
        Map<DamageKind, Double> multipliers = new EnumMap<>(DamageKind.class);
        for (DamageKind kind : DamageKind.values()) {
            multipliers.put(kind, nonNegative(section, "durability.damage_multipliers." + kind.name(), 1.0, where));
        }

        List<BoundingBox> hitboxes = new ArrayList<>();
        for (Map<?, ?> entry : section.getMapList("durability.hitboxes")) {
            Vector3f min = point(entry.get("min"), where);
            Vector3f max = point(entry.get("max"), where);
            hitboxes.add(new BoundingBox(min.x, min.y, min.z, max.x, max.y, max.z));
        }
        if (hitboxes.isEmpty()) { // roughly the base mob
            double half = 0.45 * baseScale;
            hitboxes.add(new BoundingBox(-half, 0.0, -half, half, 0.9 * baseScale, half));
        }

        return new Durability(positive(section, "durability.health", 100.0, where),
                section.getBoolean("durability.protect_riders", false),
                multipliers,
                nonNegative(section, "durability.smoke_below", 0.3, where),
                nonNegative(section, "durability.destroy_rider_damage", 1000.0, where),
                positive(section, "durability.repair_seconds", 30.0, where),
                List.copyOf(hitboxes));
    }

    private static Vector3f point(Object value, String where) {
        if (!(value instanceof List<?> list) || list.size() != 3 || !list.stream().allMatch(Number.class::isInstance)) {
            throw new ConfigException(where + "every hitbox needs min: [x, y, z] and max: [x, y, z].");
        }
        return new Vector3f(((Number) list.get(0)).floatValue(), ((Number) list.get(1)).floatValue(), ((Number) list.get(2)).floatValue());
    }

    private static List<Seat> parseSeats(ConfigurationSection section, String where) {
        List<Map<?, ?>> raw = section.getMapList("seats");
        if (raw.size() > MAX_EXTRA_SEATS) throw new ConfigException(where + "at most " + MAX_EXTRA_SEATS + " extra seats are supported.");

        List<Seat> seats = new ArrayList<>();
        for (Map<?, ?> entry : raw) {
            if (!(entry.get("offset") instanceof List<?> offset) || offset.size() != 3 || !offset.stream().allMatch(Number.class::isInstance)) {
                throw new ConfigException(where + "every seat needs offset: [x, y, z].");
            }

            Vector3f position = new Vector3f(((Number) offset.get(0)).floatValue(), ((Number) offset.get(1)).floatValue(), ((Number) offset.get(2)).floatValue());
            boolean drive = entry.get("drive") instanceof Boolean value && value;
            seats.add(new Seat(position, drive));
        }
        return List.copyOf(seats);
    }

    /**
     * Model transformation for a vehicle heading {@code yawDegrees}; the model turns about its own centre.
     * With a turret, {@code model.offset} is measured from the ground like the turret's, so the display's
     * {@code attachHeight} is taken off; without one it is measured from the seat.
     */
    public Transformation transformation(double yawDegrees, double attachHeight) {
        float vehicleYaw = (float) Math.toRadians(-yawDegrees);
        float modelYaw = (float) Math.toRadians(-(yawDegrees + yawOffset));
        Vector3f translation = new Vector3f(modelOffset).rotateY(vehicleYaw);
        if (groundedModel()) translation.y -= (float) attachHeight;
        return new Transformation(translation, new AxisAngle4f(modelYaw, 0.0f, 1.0f, 0.0f), new Vector3f(modelScale), new AxisAngle4f());
    }

    private static EntityType parseEntityType(String value, String where) {
        EntityType type;
        try {
            type = EntityType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ConfigException(where + "unknown base.entity '" + value + "'.");
        }

        Class<?> entityClass = type.getEntityClass();
        if (!type.isSpawnable() || entityClass == null || !LivingEntity.class.isAssignableFrom(entityClass)) {
            throw new ConfigException(where + "base.entity '" + value + "' must be a spawnable living entity.");
        }
        return type;
    }

    private static ItemDisplay.ItemDisplayTransform parseTransform(String value, String where) {
        try {
            return ItemDisplay.ItemDisplayTransform.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ConfigException(where + "unknown model.transform '" + value + "'.");
        }
    }

    private static Vector3f parseScale(ConfigurationSection section, String path, String where) {
        if (!section.isList(path)) {
            float uniform = (float) positive(section, path, 1.0, where);
            return new Vector3f(uniform, uniform, uniform);
        }

        List<Double> values = section.getDoubleList(path);
        if (values.size() != 3 || values.stream().anyMatch(value -> value <= 0)) {
            throw new ConfigException(where + path + " must be a positive number or three positive numbers [x, y, z].");
        }
        return new Vector3f(values.get(0).floatValue(), values.get(1).floatValue(), values.get(2).floatValue());
    }

    private static Vector3f vector(ConfigurationSection section, String path, float fallback, String where) {
        if (!section.isList(path)) return new Vector3f(fallback, fallback, fallback);

        List<Double> values = section.getDoubleList(path);
        if (values.size() != 3) throw new ConfigException(where + path + " must be three numbers [x, y, z].");
        return new Vector3f(values.get(0).floatValue(), values.get(1).floatValue(), values.get(2).floatValue());
    }

    private static double positive(ConfigurationSection section, String path, double fallback, String where) {
        double value = section.getDouble(path, fallback);
        if (value <= 0) throw new ConfigException(where + path + " must be greater than 0.");
        return value;
    }

    private static double nonNegative(ConfigurationSection section, String path, double fallback, String where) {
        double value = section.getDouble(path, fallback);
        if (value < 0) throw new ConfigException(where + path + " cannot be negative.");
        return value;
    }
}
