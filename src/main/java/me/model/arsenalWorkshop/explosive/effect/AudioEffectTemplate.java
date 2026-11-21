package me.model.arsenalWorkshop.explosive.effect;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

import java.util.Objects;

public record AudioEffectTemplate(String sound, float volume, float pitch) implements ExplosiveEffectTemplate {
    public AudioEffectTemplate {
        Objects.requireNonNull(sound, "sound");

        if (sound.isBlank()) {
            throw new IllegalArgumentException("sound must not be blank");
        }

        if (volume < 0.0F) {
            throw new IllegalArgumentException("volume must be >= 0");
        }

        if (pitch <= 0.0F) {
            throw new IllegalArgumentException("pitch must be > 0");
        }
    }

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.AUDIO;
    }
}