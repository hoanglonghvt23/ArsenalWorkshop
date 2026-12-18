package me.model.arsenalWorkshop.vehicle;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.UUID;

/**
 * What weapons and explosives know about vehicles. It is created before them and bound to the vehicle service
 * later (the service needs the rocket service, which needs this).
 */
public final class VehicleTargets {
    /** A ray that reached a vehicle's hitbox. */
    public record Hit(UUID vehicleId, Vector point, double distance) {
    }

    private VehicleService service;

    private VehicleAssemblyService assembly;

    /** Unfinished vehicle frames are hit through the same calls as vehicles. */
    public void bind(VehicleAssemblyService assembly) {
        this.assembly = assembly;
    }

    public void bind(VehicleService service) {
        this.service = service;
    }

    /** True for vehicle bases and for riders protected by their vehicle: projectiles must not treat them as targets. */
    public boolean isShielded(Entity entity) {
        return service != null && (service.isVehicle(entity) || service.isProtectedRider(entity));
    }

    /**
     * First vehicle hitbox crossed by the ray, or null. The vehicle {@code shooterId} rides and {@code ignoredId}
     * are skipped (both may be null).
     */
    public Hit rayTrace(World world, Vector from, Vector direction, double length, UUID shooterId, UUID ignoredId) {
        Hit vehicle = service == null ? null : service.rayTrace(world, from, direction, length, shooterId, ignoredId);
        Hit frame = assembly == null ? null : assembly.rayTrace(world, from, direction, length, ignoredId);
        if (vehicle == null || frame != null && frame.distance() < vehicle.distance()) return frame;
        return vehicle;
    }

    /** The flying helicopter closest to the line of sight inside the cone, or null. */
    public UUID findAirTarget(World world, Vector eye, Vector direction, double range, double coneDegrees, UUID viewerId) {
        return service == null ? null : service.findAirTarget(world, eye, direction, range, coneDegrees, viewerId);
    }

    /** Where a heat seeker aims; null when the target landed or is gone. */
    public Vector airPosition(World world, UUID vehicleId) {
        return service == null ? null : service.airPosition(world, vehicleId);
    }

    public void warn(UUID vehicleId, float pitch) {
        if (service != null) service.warn(vehicleId, pitch);
    }

    public void damage(UUID vehicleId, DamageKind kind, double amount) {
        if (service != null) service.damage(vehicleId, kind, amount);
        if (assembly != null) assembly.damage(vehicleId, kind, amount);
    }

    public void explode(Location origin, double radius, double damage, boolean reduceWithDistance) {
        if (service != null) service.explode(origin, radius, damage, reduceWithDistance);
        if (assembly != null) assembly.explode(origin, radius, damage, reduceWithDistance);
    }
}
