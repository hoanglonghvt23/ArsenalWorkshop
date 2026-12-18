package me.model.arsenalWorkshop.vehicle;

import java.util.UUID;

/** Live state of one vehicle. Keeps only ids and numbers, never entity or world references. */
final class VehicleRuntime {
    final VehicleTemplate template;
    final UUID baseId;
    final UUID displayId;
    /** Item displays of the turret and the gun (null when the template has none). */
    final UUID turretId;
    final UUID gunId;

    /** Helicopter rotor displays (null otherwise). */
    UUID rotorId;
    UUID tailRotorId;
    /** Helicopter flight: engine power 0..1, side and vertical speed, rotor angle. */
    double engine;
    boolean started;
    boolean airborne;
    /** A heat seeker knocked the engine out; cleared by a full repair. */
    boolean engineFailed;
    boolean exitKeyHeld;
    double hoverY;
    double side;
    double lift;
    double rotorAngle;
    /** The velocity commanded last tick, to measure impacts. */
    double sentX;
    double sentY;
    double sentZ;

    /** Rider of the driver's seat (the base entity itself). */
    UUID driverId;
    /** Per extra seat: the invisible carrier entity (exists only while the seat is taken) and the player in it. */
    final UUID[] seatEntityIds;
    final UUID[] seatOccupants;

    /** Signed speed along the heading, blocks per tick (negative = reversing). */
    double speed;
    /** Heading in degrees, Minecraft convention (0 = south, increases clockwise seen from above). Never wrapped. */
    double yaw;
    /** Yaw the model was last rotated to. */
    double shownYaw;
    /** Position at the last tick, to measure how far the vehicle really got (walls stop it). */
    double lastX;
    double lastZ;
    /** Ticks since the base was last on the ground; a few are tolerated so slopes do not cut the controls. */
    int airTicks;
    /** The vehicle moved or turned last tick, so the extra seats need one more update to settle. */
    boolean wasMoving;

    /** Turret heading in world degrees and gun elevation in degrees above the horizon. */
    double turretYaw;
    double gunElevation;
    /** Values the turret and gun displays were last sent with. */
    double shownTurretYaw;
    double shownGunElevation;
    double shownHullYaw;
    /** Height of the display attach point above the vehicle origin, measured after spawning. */
    double attachHeight;
    /** True once {@link #attachHeight} is known and the turret and gun are visible. */
    boolean partsReady;
    /** When the cannon can fire again (epoch millis). */
    long cooldownUntil;
    /** Shells in the cannon, and when the running reload ends (0 = not reloading). */
    int loaded;
    long reloadUntil;
    double health;
    /** Ticks of running left in the tank (unused when the template needs no fuel). */
    int fuel;
    boolean destroyed;
    int ticks;
    /** The vehicle's chest, or null when the template has none. */
    org.bukkit.inventory.Inventory storage;
    /** Gun sight: whether it is up and whether the gun has reached the aim. */
    boolean sighted;
    boolean aligned;
    boolean outOfElevation;

    VehicleRuntime(VehicleTemplate template, UUID baseId, UUID displayId, UUID turretId, UUID gunId, double yaw, double x, double z) {
        this.template = template;
        this.baseId = baseId;
        this.displayId = displayId;
        this.turretId = turretId;
        this.gunId = gunId;
        this.yaw = yaw;
        this.shownYaw = yaw;
        this.health = template.durability().health();
        this.loaded = template.cannon() == null ? 0 : template.cannon().magazineSize();
        this.turretYaw = yaw;
        this.shownTurretYaw = yaw;
        this.shownHullYaw = yaw;
        this.lastX = x;
        this.lastZ = z;
        this.seatEntityIds = new UUID[template.seats().size()];
        this.seatOccupants = new UUID[template.seats().size()];
    }

    /** True if somebody is in a seat that can steer. */
    boolean hasController() {
        if (driverId != null) return true;

        for (int i = 0; i < seatOccupants.length; i++) {
            if (seatOccupants[i] != null && template.seats().get(i).drive()) return true;
        }
        return false;
    }

    /** True while the vehicle needs ticking: somebody steers it or it is still rolling. */
    boolean isActive() {
        return speed != 0.0 || engine > 0.0 || hasController() || isSmoking();
    }

    boolean hasFuel() {
        return template.fuel() == null || fuel > 0;
    }

    void burnFuel() {
        if (template.fuel() != null && fuel > 0) fuel--;
    }

    boolean isSmoking() {
        return health < template.durability().health() * template.durability().smokeBelow();
    }
}
