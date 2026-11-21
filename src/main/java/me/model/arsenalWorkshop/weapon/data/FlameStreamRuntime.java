package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.weapon.template.FlamethrowerTemplate;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

/**
 * State of one short-lived flame stream. Holds ids and numbers only, never Player or World references.
 */
public final class FlameStreamRuntime {
    private final UUID ownerId;
    private final UUID worldId;
    private final FlamethrowerTemplate template;
    private final double damage;
    private final double maxDistance;
    private final Vector velocity;

    private double x;
    private double y;
    private double z;
    private double distanceTravelled;

    public FlameStreamRuntime(
            UUID ownerId,
            UUID worldId,
            FlamethrowerTemplate template,
            double damage,
            double maxDistance,
            Vector position,
            Vector direction,
            double speed
    ) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.template = Objects.requireNonNull(template, "template");
        this.damage = damage;
        this.maxDistance = maxDistance;
        this.x = position.getX();
        this.y = position.getY();
        this.z = position.getZ();
        this.velocity = direction.clone().normalize().multiply(speed);
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public FlamethrowerTemplate getTemplate() {
        return template;
    }

    public double getDamage() {
        return damage;
    }

    public Vector getPosition() {
        return new Vector(x, y, z);
    }

    public Vector getVelocity() {
        return velocity.clone();
    }

    public void advance(double stepLength) {
        x += velocity.getX();
        y += velocity.getY();
        z += velocity.getZ();
        distanceTravelled += stepLength;
    }

    public boolean isExpired() {
        return distanceTravelled >= maxDistance;
    }
}
