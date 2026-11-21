package me.model.arsenalWorkshop.weapon.data;

import org.bukkit.Location;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class ShotResult {
    private final Location origin;
    private final Vector direction;
    private final double distance;
    private final RayTraceResult rayTraceResult;

    public ShotResult(Location origin, Vector direction, double distance, RayTraceResult rayTraceResult) {
        this.origin = origin.clone();
        this.direction = direction.clone();
        this.distance = distance;
        this.rayTraceResult = rayTraceResult;
    }

    public Location getOrigin() {
        return origin.clone();
    }

    public Vector getDirection() {
        return direction.clone();
    }

    public double getRemainingDistance() {
        return distance;
    }

    public RayTraceResult getRayTraceResult() {
        return rayTraceResult;
    }

    public boolean hasHit() {
        return rayTraceResult != null && rayTraceResult.getHitPosition() != null;
    }

    public Location getHitLocation() {
        if (!hasHit()) {
            return null;
        }

        return rayTraceResult.getHitPosition().toLocation(origin.getWorld());
    }
}