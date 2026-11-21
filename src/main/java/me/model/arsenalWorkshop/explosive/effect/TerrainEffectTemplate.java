package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

/**
 * Destroys blocks around the detonation like TNT.
 *
 * @param radius              sphere radius in blocks
 * @param maxBlastResistance  strongest block (by vanilla blast resistance) the blast can break at its center;
 *                            the limit falls off towards the edge. Stone is 6, obsidian 1200
 * @param dropChance          chance (0-1) that a destroyed block drops its items
 */
public record TerrainEffectTemplate(
        double radius,
        double maxBlastResistance,
        double dropChance
) implements ExplosiveEffectTemplate {
    public static final double MAX_RADIUS = 16.0;

    public TerrainEffectTemplate {
        if (radius <= 0.0 || radius > MAX_RADIUS) {
            throw new IllegalArgumentException("radius must be > 0 and <= " + MAX_RADIUS);
        }
        if (maxBlastResistance < 0.0) throw new IllegalArgumentException("max_blast_resistance must be >= 0");
        if (dropChance < 0.0 || dropChance > 1.0) throw new IllegalArgumentException("drop_chance must be between 0 and 1");
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.TERRAIN;
    }
}
