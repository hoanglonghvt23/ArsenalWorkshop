package me.model.arsenalWorkshop.weapon.processor;

import org.bukkit.util.Vector;

import java.util.Random;

public final class SpreadProcessor {

    private final Random random = new Random();

    public Vector apply(Vector direction, double spread) {
        Vector normalizedDirection = direction.clone().normalize();

        if (spread <= 0.0) {
            return normalizedDirection;
        }

        Vector right = getPerpendicular(normalizedDirection);
        Vector up = normalizedDirection.clone().crossProduct(right).normalize();

        double yawOffset = (random.nextDouble() * 2.0 - 1.0) * spread;
        double pitchOffset = (random.nextDouble() * 2.0 - 1.0) * spread;

        return normalizedDirection
                .add(right.multiply(Math.tan(Math.toRadians(yawOffset))))
                .add(up.multiply(Math.tan(Math.toRadians(pitchOffset))))
                .normalize();
    }

    private Vector getPerpendicular(Vector direction) {
        Vector reference = Math.abs(direction.getY()) < 0.999
                ? new Vector(0, 1, 0)
                : new Vector(1, 0, 0);

        return direction.clone().crossProduct(reference).normalize();
    }
}