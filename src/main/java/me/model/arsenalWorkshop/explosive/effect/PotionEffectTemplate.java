package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

public record PotionEffectTemplate(PotionEffectType effectType, int durationTicks, int amplifier, double radius) implements ExplosiveEffectTemplate {

    public PotionEffectTemplate {
        Objects.requireNonNull(effectType, "effectType");

        if (durationTicks <= 0) {
            throw new IllegalArgumentException("durationTicks must be > 0");
        }

        if (amplifier < 0) {
            throw new IllegalArgumentException("amplifier must be >= 0");
        }

        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.POTION;
    }
}