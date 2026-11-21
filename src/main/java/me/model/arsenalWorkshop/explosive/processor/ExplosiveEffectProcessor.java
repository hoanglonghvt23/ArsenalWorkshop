package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

public interface ExplosiveEffectProcessor<T extends ExplosiveEffectTemplate> {

    ExplosiveEffectType getType();

    void process(ExplosiveEffectContext context, T template);
}