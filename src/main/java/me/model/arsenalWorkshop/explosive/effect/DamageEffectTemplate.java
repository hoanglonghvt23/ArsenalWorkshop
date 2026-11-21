package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public record DamageEffectTemplate(double damage, double radius, boolean reduceDamage) implements ExplosiveEffectTemplate {
    public DamageEffectTemplate {
        if (damage < 0.0) {
            throw new IllegalArgumentException("damage must be >= 0");
        }
        if (radius <= 0.0) {
            throw new IllegalArgumentException("radius must be > 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.DAMAGE;
    }
}