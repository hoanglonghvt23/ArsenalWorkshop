package me.model.arsenalWorkshop.weapon.template;

import org.bukkit.Particle;

import java.util.Objects;

/**
 * Flame stream settings of a weapon. Range, spread cone and per-hit damage come from the weapon
 * range, spread and damage.body values.
 *
 * @param speed blocks travelled per tick by each flame stream
 * @param hitRadius extra margin around entity hitboxes used for hit detection
 * @param hitIntervalTicks minimum ticks between two damaging hits on the same target by the same shooter
 * @param burnTicks fire duration applied to a hit entity
 * @param particle visual particle of the stream
 * @param particleCount particles per stream per tick
 * @param igniteBlocks whether a stream hitting a block may place fire next to it
 */
public record FlamethrowerTemplate(
        double speed,
        double hitRadius,
        int hitIntervalTicks,
        int burnTicks,
        Particle particle,
        int particleCount,
        boolean igniteBlocks
) {
    public FlamethrowerTemplate {
        Objects.requireNonNull(particle, "particle");
        if (speed <= 0.0) throw new IllegalArgumentException("flame.speed must be > 0");
        if (hitRadius < 0.0) throw new IllegalArgumentException("flame.hit_radius must be >= 0");
        if (hitIntervalTicks < 1) throw new IllegalArgumentException("flame.hit_interval_ticks must be >= 1");
        if (burnTicks < 0) throw new IllegalArgumentException("flame.burn_ticks must be >= 0");
        if (particleCount < 0) throw new IllegalArgumentException("flame.particle_count must be >= 0");
    }
}
