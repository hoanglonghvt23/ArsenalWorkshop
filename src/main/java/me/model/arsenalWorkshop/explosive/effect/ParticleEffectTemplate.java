package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Color;
import org.bukkit.Particle;

import java.util.Objects;

public record ParticleEffectTemplate(Particle particle, int count, double radius, Color color) implements ExplosiveEffectTemplate {

    public ParticleEffectTemplate {
        Objects.requireNonNull(particle, "particle");

        if (count <= 0) throw new IllegalArgumentException("count must be > 0");
        if (radius < 0.0) throw new IllegalArgumentException("radius must be >= 0");

        if (particle.getDataType() == Color.class && color == null) {
            throw new IllegalArgumentException("Particle " + particle + " requires a color");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.PARTICLE;
    }
}