package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.data.SmokeEffectRuntime;
import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;

public final class SmokeEffectProcessor implements ExplosiveEffectProcessor<SmokeEffectTemplate> {

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.SMOKE;
    }

    @Override
    public void process(ExplosiveEffectContext context, SmokeEffectTemplate template) {
        Location origin = context.origin();

        SmokeEffectRuntime runtime = new SmokeEffectRuntime(
                context.world().getUID(),
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                template
        );

        context.persistentEffectRegistry().register(runtime);
    }
}