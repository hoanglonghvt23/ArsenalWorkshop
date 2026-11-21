package me.model.arsenalWorkshop.explosive;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveEffectProcessor;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class ExplosiveEffectDispatcher {

    private final Map<ExplosiveEffectType, ExplosiveEffectProcessor<?>> processors = new EnumMap<>(ExplosiveEffectType.class);

    public ExplosiveEffectDispatcher(Collection<ExplosiveEffectProcessor<?>> processors) {
        Objects.requireNonNull(processors, "processors");

        for (ExplosiveEffectProcessor<?> processor : processors) {
            ExplosiveEffectProcessor<?> previous = this.processors.putIfAbsent(processor.getType(), processor);
            if (previous != null) throw new IllegalArgumentException("Duplicate explosive effect processor: " + processor.getType());
        }
    }

    public void process(ExplosiveEffectContext context, ExplosiveEffectTemplate template) {
        ExplosiveEffectProcessor<?> processor = processors.get(template.getType());
        if (processor == null) throw new IllegalStateException("No processor registered for explosive effect: " + template.getType());

        processUnchecked(processor, context, template);
    }

    @SuppressWarnings("unchecked")
    private <T extends ExplosiveEffectTemplate> void processUnchecked(
            ExplosiveEffectProcessor<?> processor,
            ExplosiveEffectContext context,
            ExplosiveEffectTemplate template
    ) {
        ((ExplosiveEffectProcessor<T>) processor).process(context, (T) template);
    }
}
