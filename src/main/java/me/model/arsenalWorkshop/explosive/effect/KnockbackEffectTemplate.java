package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public record KnockbackEffectTemplate(double radius, double strength, boolean reduceWithDistance) implements ExplosiveEffectTemplate {

    public KnockbackEffectTemplate {
        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
        }

        if (strength < 0.0) {
            throw new IllegalArgumentException("strength must be >= 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.KNOCKBACK;
    }
}