package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.FlashEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public final class FlashEffectProcessor implements ExplosiveEffectProcessor<FlashEffectTemplate> {
    private static final double MIN_DISTANCE_SQUARED = 0.0001;
    private static final double VIEW_ANGLE = 120.0;
    private static final double MINIMUM_DOT = Math.cos(Math.toRadians(VIEW_ANGLE * 0.5));

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.FLASH;
    }

    @Override
    public void process(ExplosiveEffectContext context, FlashEffectTemplate template) {
        Location origin = context.origin();
        double radius = template.radius();
        double radiusSquared = radius * radius;

        for (Entity entity : context.world().getNearbyEntities(origin, radius, radius, radius)) {
            if (!(entity instanceof Player player)) continue;

            Location eyeLocation = player.getEyeLocation();

            if (eyeLocation.distanceSquared(origin) > radiusSquared) continue;
            if (!isLookingAtFlash(eyeLocation, origin)) continue;

            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.BLINDNESS,
                    template.durationTicks(),
                    0
            ));
        }
    }

    private boolean isLookingAtFlash(Location eyeLocation, Location flashLocation) {
        Vector toFlash = flashLocation.toVector().subtract(eyeLocation.toVector());

        if (toFlash.lengthSquared() <= MIN_DISTANCE_SQUARED) return true;

        Vector lookDirection = eyeLocation.getDirection().normalize();
        toFlash.normalize();

        return lookDirection.dot(toFlash) >= MINIMUM_DOT;
    }
}