package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.KnockbackEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

public final class KnockbackEffectProcessor implements ExplosiveEffectProcessor<KnockbackEffectTemplate> {

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.KNOCKBACK;
    }

    @Override
    public void process(ExplosiveEffectContext context, KnockbackEffectTemplate template) {
        Location origin = context.origin();
        double radius = template.radius();
        double radiusSquared = radius * radius;

        for (Entity entity : context.world().getNearbyEntities(origin, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living)) continue;

            Location location = living.getLocation();
            double distanceSquared = location.distanceSquared(origin);

            if (distanceSquared > radiusSquared) continue;

            Vector direction = location.toVector().subtract(origin.toVector());

            if (direction.lengthSquared() < 0.0001) direction.setY(1.0);

            double multiplier = template.strength();

            if (template.reduceWithDistance()) {
                double distance = Math.sqrt(distanceSquared);
                multiplier *= Math.max(0.0, 1.0 - distance / radius);
            }

            Vector knockback = direction.normalize().multiply(multiplier);
            living.setVelocity(living.getVelocity().add(knockback));
        }
    }
}