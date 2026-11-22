package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Objects;

/**
 * A lingering area left behind by an explosion. Every pulse it re-applies its potion effects (good or bad,
 * for example poison or regeneration) and optionally sets entities on fire to everything standing inside.
 */
public record ZoneEffectTemplate(
        double radius,
        double height,
        int durationTicks,
        int pulseIntervalTicks,
        List<ZonePotion> potions,
        int fireTicks,
        boolean playersOnly,
        Particle particle,
        Color color,
        int particleCount
) implements ExplosiveEffectTemplate {

    public record ZonePotion(PotionEffectType type, int durationTicks, int amplifier) {
        public ZonePotion {
            Objects.requireNonNull(type, "type");

            if (durationTicks <= 0) throw new IllegalArgumentException("potion duration must be > 0");
            if (amplifier < 0) throw new IllegalArgumentException("potion amplifier must be >= 0");
        }
    }

    public ZoneEffectTemplate {
        Objects.requireNonNull(particle, "particle");

        if (radius <= 0.0) throw new IllegalArgumentException("radius must be > 0");
        if (height <= 0.0) throw new IllegalArgumentException("height must be > 0");
        if (durationTicks <= 0) throw new IllegalArgumentException("durationTicks must be > 0");
        if (pulseIntervalTicks <= 0) throw new IllegalArgumentException("pulseIntervalTicks must be > 0");
        if (fireTicks < 0) throw new IllegalArgumentException("fireTicks must be >= 0");
        if (particleCount < 0) throw new IllegalArgumentException("particleCount must be >= 0");

        Class<?> dataType = particle.getDataType();

        if (dataType != Void.class && dataType != Color.class) {
            throw new IllegalArgumentException("Particle " + particle + " requires unsupported data type: " + dataType.getSimpleName());
        }

        if (dataType == Color.class && color == null) throw new IllegalArgumentException("Particle " + particle + " requires a color");

        potions = List.copyOf(potions == null ? List.<ZonePotion>of() : potions);

        if (potions.isEmpty() && fireTicks == 0) throw new IllegalArgumentException("a zone needs at least one potion or fire_seconds");
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.ZONE;
    }
}
