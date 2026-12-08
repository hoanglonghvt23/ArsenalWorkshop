package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.vehicle.VehicleTargets;
import me.model.arsenalWorkshop.weapon.data.RocketRuntime;
import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.GameMode;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Objects;

/**
 * Moves one rocket by one tick using a swept ray trace, so fast rockets cannot tunnel through
 * thin blocks or entities.
 */
public final class RocketProcessor {
    /** Ticks after launch during which the shooter cannot be hit by their own rocket. */
    private static final int OWNER_GRACE_TICKS = 5;
    private static final double RAY_SIZE = 0.15;
    private static final double TRACER_SPACING = 2.0;
    /** Distance the detonation point is pulled back from the surface so effects do not start inside a block. */
    private static final double SURFACE_OFFSET = 0.1;

    /**
     * @param finished true when the rocket must be removed
     * @param impact where to detonate, or null when the rocket ended without detonating
     */
    public record Result(boolean finished, Location impact) {
        private static final Result FLYING = new Result(false, null);
    }

    private final VehicleTargets vehicles;

    public RocketProcessor(VehicleTargets vehicles) {
        this.vehicles = Objects.requireNonNull(vehicles, "vehicles");
    }

    public Result step(RocketRuntime rocket, World world) {
        Objects.requireNonNull(rocket, "rocket");
        Objects.requireNonNull(world, "world");

        rocket.applyGravity();

        Vector from = rocket.getPosition();
        Vector velocity = rocket.getVelocity();
        double stepLength = velocity.length();

        if (stepLength <= 0.0) return new Result(true, null);

        Vector direction = velocity.clone().multiply(1.0 / stepLength);

        if (!world.getWorldBorder().isInside(from.toLocation(world))) return new Result(true, null);

        boolean ownerImmune = rocket.getTicksLived() < OWNER_GRACE_TICKS;

        RayTraceResult hit = world.rayTrace(
                from.toLocation(world),
                direction,
                stepLength,
                FluidCollisionMode.NEVER,
                true,
                RAY_SIZE,
                entity -> isTarget(entity, rocket, ownerImmune)
        );

        VehicleTargets.Hit vehicleHit = vehicles.rayTrace(world, from, direction, stepLength,
                ownerImmune ? rocket.getOwnerId() : null, rocket.getIgnoredEntityId());
        if (vehicleHit != null && (hit == null || vehicleHit.distance() < hit.getHitPosition().distance(from))) {
            Vector point = vehicleHit.point().subtract(direction.clone().multiply(SURFACE_OFFSET));
            return new Result(true, point.toLocation(world));
        }

        if (hit != null) {
            Vector hitPosition = hit.getHitPosition().subtract(direction.clone().multiply(SURFACE_OFFSET));
            return new Result(true, hitPosition.toLocation(world));
        }

        rocket.advance(stepLength);

        Vector position = rocket.getPosition();
        Location current = position.toLocation(world);

        if (!world.isChunkLoaded(current.getBlockX() >> 4, current.getBlockZ() >> 4)) return new Result(true, null);
        if (current.getY() < world.getMinHeight() - 16 || current.getY() > world.getMaxHeight() + 64) return new Result(true, null);

        if (rocket.getIgnoredEntityId() != null) spawnTracer(world, rocket.getTemplate(), from.toLocation(world), current);
        else spawnTrail(world, rocket.getTemplate(), current);

        if (rocket.isExpired()) return new Result(true, current);

        return Result.FLYING;
    }

    private boolean isTarget(Entity entity, RocketRuntime rocket, boolean ownerImmune) {
        if (!(entity instanceof LivingEntity living)) return false;
        if (living.isDead() || vehicles.isShielded(entity)) return false;
        if (entity.getUniqueId().equals(rocket.getIgnoredEntityId())) return false;
        if (ownerImmune && entity.getUniqueId().equals(rocket.getOwnerId())) return false;
        return !(entity instanceof Player player) || player.getGameMode() != GameMode.SPECTATOR;
    }

    /** A line of particles over this tick's flight, forced so it is visible beyond the normal 32 blocks. */
    private void spawnTracer(World world, RocketTemplate template, Location from, Location to) {
        if (template.trailParticle() == null) return;

        Vector step = to.toVector().subtract(from.toVector());
        int points = Math.max(1, (int) Math.ceil(step.length() / TRACER_SPACING));
        step.multiply(1.0 / points);
        Location point = from.clone();
        for (int i = 0; i < points; i++) {
            point.add(step);
            world.spawnParticle(template.trailParticle(), point, 1, 0.0, 0.0, 0.0, 0.0, null, true);
        }
    }

    private void spawnTrail(World world, RocketTemplate template, Location location) {
        if (template.trailParticle() == null || template.trailCount() <= 0) return;

        world.spawnParticle(template.trailParticle(), location, template.trailCount(), 0.05, 0.05, 0.05, 0.0);
    }
}
