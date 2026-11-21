package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public record FlashEffectTemplate(double radius, int durationTicks) implements ExplosiveEffectTemplate {
    public FlashEffectTemplate {
        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
        }

        if (durationTicks <= 0) {
            throw new IllegalArgumentException("durationTicks must be > 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.FLASH;
    }
}