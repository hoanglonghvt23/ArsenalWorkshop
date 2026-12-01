package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Material;
import org.bukkit.Particle;

import java.util.Objects;

public record SmokeEffectTemplate(
        double radius,
        int durationTicks,
        int expandTicks,
        int updateIntervalTicks,
        int particleCount,
        Particle particle,
        Material solidBlock,
        int maxCells,
        double interiorSkip
) implements ExplosiveEffectTemplate {

    public SmokeEffectTemplate {
        Objects.requireNonNull(particle, "particle");

        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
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

        if (solidBlock != null && !solidBlock.isBlock()) {
            throw new IllegalArgumentException("solid_block must be a block material: " + solidBlock);
        }

        if (interiorSkip < 0.0 || interiorSkip > 0.9) {
            throw new IllegalArgumentException("interior_skip must be between 0 and 0.9");
        }

        if (maxCells < 1 || maxCells > 5000) {
            throw new IllegalArgumentException("max_cells must be between 1 and 5000");
        }
    }

    /** True when the smoke also builds an opaque body out of one item display per block cell. */
    public boolean isSolid() {
        return solidBlock != null;
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.SMOKE;
    }
}