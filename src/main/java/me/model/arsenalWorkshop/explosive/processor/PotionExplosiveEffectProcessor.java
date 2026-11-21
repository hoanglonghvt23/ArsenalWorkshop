package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.PotionEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;

public final class PotionExplosiveEffectProcessor implements ExplosiveEffectProcessor<PotionEffectTemplate> {

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.POTION;
    }

    @Override
    public void process(ExplosiveEffectContext context, PotionEffectTemplate template) {
        Location origin = context.origin();
        double radius = template.radius();
        double radiusSquared = radius * radius;

        PotionEffect potionEffect = new PotionEffect(template.effectType(), template.durationTicks(), template.amplifier());

        for (Entity entity : context.world().getNearbyEntities(origin, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living.getLocation().distanceSquared(origin) > radiusSquared) continue;

            living.addPotionEffect(potionEffect);
        }
    }
}