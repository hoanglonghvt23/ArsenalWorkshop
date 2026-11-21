package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.type.HitLocation;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;

public final class HitLocationProcessor {
    public HitLocation determine(LivingEntity entity, Location hitLocation) {
        BoundingBox boundingBox = entity.getBoundingBox();

        double minY = boundingBox.getMinY();
        double maxY = boundingBox.getMaxY();
        double height = maxY - minY;

        if (height <= 0.0) {
            Bukkit.getLogger().info("Body Shot");
            return HitLocation.BODY;
        }

        double relativeY = (hitLocation.getY() - minY) / height;

        if (relativeY >= 0.66) {
            Bukkit.getLogger().info("Head Shot");
            return HitLocation.HEAD;
        }

        if (relativeY <= 0.33) {
            Bukkit.getLogger().info("Feet Shot");
            return HitLocation.FEET;
        }

        Bukkit.getLogger().info("Body Shot 2");
        return HitLocation.BODY;
    }
}