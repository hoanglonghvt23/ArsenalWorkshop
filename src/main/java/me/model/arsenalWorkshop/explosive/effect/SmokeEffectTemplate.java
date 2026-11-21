package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Particle;

import java.util.Objects;

public record SmokeEffectTemplate(
        double radius,
        double height,
        int durationTicks,
        int expandTicks,
        int updateIntervalTicks,
        int particleCount,
        Particle particle
) implements ExplosiveEffectTemplate {

    public SmokeEffectTemplate {
        Objects.requireNonNull(particle, "particle");

        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
        }

        if (height <= 0.0) {
            throw new IllegalArgumentException("height must be > 0");
        }

        if (durationTicks <= 0) {
            throw new IllegalArgumentException("durationTicks must be > 0");
        }

        if (expandTicks < 0) {
            throw new IllegalArgumentException("expandTicks must be >= 0");
        }

        if (updateIntervalTicks <= 0) {
            throw new IllegalArgumentException("updateIntervalTicks must be > 0");
        }

        if (particleCount <= 0) {
            throw new IllegalArgumentException("particleCount must be > 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.SMOKE;
    }
}