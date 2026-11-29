package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.type.HitLocation;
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
            return HitLocation.BODY;
        }

        double relativeY = (hitLocation.getY() - minY) / height;

        if (relativeY >= 0.66) {
            return HitLocation.HEAD;
        }

        if (relativeY <= 0.33) {
            return HitLocation.FEET;
        }

        return HitLocation.BODY;
    }
}