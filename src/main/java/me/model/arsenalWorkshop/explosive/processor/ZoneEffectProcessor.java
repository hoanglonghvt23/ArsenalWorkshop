package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.data.ZoneEffectRuntime;
import me.model.arsenalWorkshop.explosive.effect.ZoneEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;

public final class ZoneEffectProcessor implements ExplosiveEffectProcessor<ZoneEffectTemplate> {

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.ZONE;
    }

    @Override
    public void process(ExplosiveEffectContext context, ZoneEffectTemplate template) {
        Location origin = context.origin();

        context.persistentEffectRegistry().register(new ZoneEffectRuntime(
                context.world().getUID(),
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                template
        ));
    }
}
