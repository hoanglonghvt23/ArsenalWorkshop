package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.data.ShotResult;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class ProjectileVisualProcessor {

    private static final double START_DISTANCE = 0.8;
    // Wide spacing and a capped length keep the number of particle packets per shot small (at most ~20).
    private static final double STEP = 2.0;
    private static final double MAX_TRACER_LENGTH = 40.0;

    private final Map<String, Particle> particleCache = new HashMap<>();

    public void process(ShotResult shotResult, String projectileVisual) {
        Objects.requireNonNull(shotResult, "shotResult");

        if (projectileVisual == null || projectileVisual.isBlank()) {
            return;
        }

        Location origin = shotResult.getOrigin();
        World world = origin.getWorld();
        if (world == null) return;

        Vector direction = shotResult.getDirection();
        double length = direction.length();
        if (length <= 0.0) return;

        double distance = shotResult.getRemainingDistance();
        RayTraceResult rayTraceResult = shotResult.getRayTraceResult();

        if (rayTraceResult != null && rayTraceResult.getHitPosition() != null) {
            distance = rayTraceResult.getHitPosition().distance(origin.toVector());
        }

        double end = Math.min(distance, MAX_TRACER_LENGTH);
        if (end <= START_DISTANCE) return;

        Particle particle = particleCache.computeIfAbsent(projectileVisual, this::resolveParticle);

        double dx = direction.getX() / length;
        double dy = direction.getY() / length;
        double dz = direction.getZ() / length;

        for (double current = START_DISTANCE; current < end; current += STEP) {
            world.spawnParticle(particle, origin.getX() + dx * current, origin.getY() + dy * current, origin.getZ() + dz * current, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private Particle resolveParticle(String projectileVisual) {
        try {
            return Particle.valueOf(projectileVisual.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown projectile visual: " + projectileVisual, exception);
        }
    }
}
