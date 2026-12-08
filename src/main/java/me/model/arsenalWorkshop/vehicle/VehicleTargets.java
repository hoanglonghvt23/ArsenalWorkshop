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
        return service == null ? null : service.rayTrace(world, from, direction, length, shooterId, ignoredId);
    }

    public void damage(UUID vehicleId, DamageKind kind, double amount) {
        if (service != null) service.damage(vehicleId, kind, amount);
    }

    public void explode(Location origin, double radius, double damage, boolean reduceWithDistance) {
        if (service != null) service.explode(origin, radius, damage, reduceWithDistance);
    }
}
