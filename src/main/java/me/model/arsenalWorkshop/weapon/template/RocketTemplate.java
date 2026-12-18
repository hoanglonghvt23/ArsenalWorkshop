package me.model.arsenalWorkshop.weapon.template;

import org.bukkit.Particle;

import java.util.Objects;

/**
 * Rocket projectile settings of a weapon. Maximum travel distance comes from the weapon range.
 *
 * @param explosiveId explosive template triggered on impact
 * @param speed blocks travelled per tick
 * @param maxLifetimeTicks hard cap on flight time
 * @param gravity downward acceleration in blocks per tick squared
 * @param trailParticle particle spawned along the flight path, may be null
 * @param trailCount particles per tick
 */
public record RocketTemplate(
        String explosiveId,
        double speed,
        int maxLifetimeTicks,
        double gravity,
        Particle trailParticle,
        int trailCount,
        Homing homing
) {
    /** A heat seeker: it needs a lock on a flying helicopter before it fires, then turns after it. */
    public record Homing(double lockSeconds, double lockRange, double coneDegrees, double turnDegrees) {
    }

    public RocketTemplate {
        Objects.requireNonNull(explosiveId, "explosiveId");
        if (explosiveId.isBlank()) throw new IllegalArgumentException("rocket.explosive must not be blank");
        if (speed <= 0.0) throw new IllegalArgumentException("rocket.speed must be > 0");
        if (maxLifetimeTicks <= 0) throw new IllegalArgumentException("rocket.max_lifetime_ticks must be > 0");
        if (gravity < 0.0) throw new IllegalArgumentException("rocket.gravity must be >= 0");
        if (trailCount < 0) throw new IllegalArgumentException("rocket.trail_count must be >= 0");
    }
}
