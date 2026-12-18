package me.model.arsenalWorkshop.vehicle;

import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Positions and rotations of the turret and the gun. Every point is relative to the vehicle origin (the base
 * entity's feet) in world axes. Yaw follows the Minecraft convention (0 = south, clockwise seen from above),
 * elevation is degrees above the horizon.
 *
 * <p>The part displays ride the base entity, so each one sits at the seat attach point {@code attachHeight}
 * above the origin; the transformation translation moves it from there to its pivot.
 */
final class VehicleGeometry {
    private VehicleGeometry() {
    }

    static Vector3f turretPivot(VehicleTemplate template, double hullYaw) {
        return new Vector3f(template.turret().part().offset()).rotateY(radians(-hullYaw));
    }

    /** The gun's offset is given in the turret's frame, so it turns with the turret, not with the hull. */
    static Vector3f gunPivot(VehicleTemplate template, double hullYaw, double turretYaw) {
        return turretPivot(template, hullYaw).add(new Vector3f(template.gun().part().offset()).rotateY(radians(-turretYaw)));
    }

    /** Unit vector the barrel points along. */
    static Vector3f barrelDirection(double turretYaw, double elevation) {
        double yaw = Math.toRadians(turretYaw);
        double pitch = Math.toRadians(elevation);
        return new Vector3f(
                (float) (-Math.sin(yaw) * Math.cos(pitch)),
                (float) Math.sin(pitch),
                (float) (Math.cos(yaw) * Math.cos(pitch)));
    }

    static Transformation turret(VehicleTemplate template, double hullYaw, double turretYaw, double attachHeight) {
        VehicleTemplate.Part part = template.turret().part();
        Quaternionf rotation = new Quaternionf().rotateY(radians(-(turretYaw + part.yawOffset())));
        return transformation(part, turretPivot(template, hullYaw), attachHeight, rotation);
    }

    static Transformation gun(VehicleTemplate template, double hullYaw, double turretYaw, double elevation, double attachHeight) {
        VehicleTemplate.Part part = template.gun().part();
        // Turn the model to face forward (yawOffset), tilt it about X in the turret's frame, then turn it to the
        // turret heading. Tilting in that frame keeps "up" up whatever the yaw offset is.
        Quaternionf rotation = new Quaternionf().rotateY(radians(-turretYaw)).rotateX(radians(-elevation))
                .rotateY(radians(-part.yawOffset()));
        return transformation(part, gunPivot(template, hullYaw, turretYaw), attachHeight, rotation);
    }

    /** A rotor turned by {@code spin} degrees about its own vertical (main) or side (tail) axis. */
    static Transformation rotor(VehicleTemplate.Part part, double hullYaw, double spin, boolean tail, double attachHeight) {
        // offset.x is "right", which is -x for a vehicle heading south.
        Vector3f pivot = new Vector3f(-part.offset().x, part.offset().y, part.offset().z).rotateY(radians(-hullYaw));
        Quaternionf rotation = new Quaternionf().rotateY(radians(-(hullYaw + part.yawOffset())));
        if (tail) rotation.rotateX(radians(spin));
        else rotation.rotateY(radians(spin));
        return transformation(part, pivot, attachHeight, rotation);
    }

    private static Transformation transformation(VehicleTemplate.Part part, Vector3f pivot, double attachHeight, Quaternionf rotation) {
        Vector3f translation = new Vector3f(pivot.x, pivot.y - (float) attachHeight, pivot.z);
        return new Transformation(translation, rotation, new Vector3f(part.scale()), new Quaternionf());
    }

    private static float radians(double degrees) {
        return (float) Math.toRadians(degrees);
    }
}
