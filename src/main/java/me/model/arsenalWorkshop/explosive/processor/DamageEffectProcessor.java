package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.DamageEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

public final class DamageEffectProcessor implements ExplosiveEffectProcessor<DamageEffectTemplate> {

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.DAMAGE;
    }

    @Override
    public void process(ExplosiveEffectContext context, DamageEffectTemplate template) {
        Location origin = context.origin();
        double radius = template.radius();
        double radiusSquared = radius * radius;

        Entity source = context.ownerId() != null ? context.server().getPlayer(context.ownerId()) : null;

        for (Entity entity : context.world().getNearbyEntities(origin, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living)) continue;

            double distanceSquared = living.getLocation().distanceSquared(origin);
            if (distanceSquared > radiusSquared) continue;

            double damage = template.damage();

            if (template.reduceDamage()) {
                double distance = Math.sqrt(distanceSquared);
                damage *= Math.max(0.0, 1.0 - distance / radius);
            }

            if (damage <= 0.0) continue;

            if (source != null) {
                living.damage(damage, source);
            } else {
                living.damage(damage);
            }
        }
    }
}