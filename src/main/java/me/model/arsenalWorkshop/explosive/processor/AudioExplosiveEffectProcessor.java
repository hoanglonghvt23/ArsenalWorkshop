package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.AudioEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public final class AudioExplosiveEffectProcessor implements ExplosiveEffectProcessor<AudioEffectTemplate> {
    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.AUDIO;
    }

    @Override
    public void process(ExplosiveEffectContext context, AudioEffectTemplate template) {
        context.world().playSound(context.origin(), template.sound(), template.volume(), template.pitch());
    }
}