package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.ParticleEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Color;
import org.bukkit.Particle;

public final class ParticleExplosiveEffectProcessor implements ExplosiveEffectProcessor<ParticleEffectTemplate> {
    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.PARTICLE;
    }

    @Override
    public void process(ExplosiveEffectContext context, ParticleEffectTemplate template) {
        Particle particle = template.particle();
        double spread = template.radius();
        Class<?> dataType = particle.getDataType();

        if (dataType == Color.class) {
            spawnColorParticle(context, template, spread);
            return;
        }

        if (dataType != Void.class) {
            throw new IllegalArgumentException(
                    "Particle " + particle + " requires unsupported data type: " + dataType.getSimpleName()
            );
        }

        context.world().spawnParticle(
                particle,
                context.origin(),
                template.count(),
                spread,
                spread,
                spread,
                0.01
        );
    }

    private void spawnColorParticle(ExplosiveEffectContext context, ParticleEffectTemplate template, double spread) {
        Color color = template.color();

        if (color == null) {
            throw new IllegalArgumentException("Particle " + template.particle() + " requires a color");
        }

        context.world().spawnParticle(
                template.particle(),
                context.origin(),
                template.count(),
                spread,
                spread,
                spread,
                0.01,
                color
        );
    }
}