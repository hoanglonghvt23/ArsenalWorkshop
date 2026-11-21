package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public record FireEffectTemplate(
        double radius
) implements ExplosiveEffectTemplate {

    public FireEffectTemplate {
        if (radius <= 0.0) throw new IllegalArgumentException("radius must be > 0");
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.FIRE;
    }
}