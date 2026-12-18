package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.weapon.template.RocketTemplate;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

/**
 * State of one rocket in flight. Holds ids and numbers only, never Player or World references.
 */
public final class RocketRuntime {
    private final UUID ownerId;
    private final UUID worldId;
    private final RocketTemplate template;
    private final double maxDistance;
    /** An entity the rocket flies through (the vehicle that fired it), or null. */
    private final UUID ignoredEntityId;

    private double x;
    private double y;
    private double z;
    private final Vector velocity;

    /** The helicopter a heat seeker chases, or null. */
    private UUID targetId;

    private int ticksLived;
    private double distanceTravelled;

    public RocketRuntime(UUID ownerId, UUID worldId, RocketTemplate template, double maxDistance, Vector position, Vector direction) {
        this(ownerId, worldId, template, maxDistance, position, direction, null);
    }

    public RocketRuntime(UUID ownerId, UUID worldId, RocketTemplate template, double maxDistance, Vector position, Vector direction, UUID ignoredEntityId) {
        this.ignoredEntityId = ignoredEntityId;
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.template = Objects.requireNonNull(template, "template");
        this.maxDistance = maxDistance;
        this.x = position.getX();
        this.y = position.getY();
        this.z = position.getZ();
        this.velocity = direction.clone().normalize().multiply(template.speed());
    }

    public UUID getTargetId() {
        return targetId;
    }

    public void setTargetId(UUID targetId) {
        this.targetId = targetId;
    }

    /** Turns the velocity towards a point by at most {@code maxRadians}, keeping the speed. */
    public void steer(Vector aim, double maxRadians) {
        Vector wanted = aim.clone().subtract(getPosition());
        if (wanted.lengthSquared() < 1.0e-6) return;

        double speed = velocity.length();
        wanted.normalize();
        Vector current = velocity.clone().normalize();
        double angle = current.angle(wanted);
        if (angle > maxRadians) wanted = current.multiply(1.0 - maxRadians / angle).add(wanted.multiply(maxRadians / angle)).normalize();
        velocity.copy(wanted.multiply(speed));
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getIgnoredEntityId() {
        return ignoredEntityId;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public RocketTemplate getTemplate() {
        return template;
    }

    public double getMaxDistance() {
        return maxDistance;
    }

    public Vector getPosition() {
        return new Vector(x, y, z);
    }

    public Vector getVelocity() {
        return velocity.clone();
    }

    public int getTicksLived() {
        return ticksLived;
    }

    public double getDistanceTravelled() {
        return distanceTravelled;
    }

    /** Applies gravity to the velocity for the upcoming step. */
    public void applyGravity() {
        velocity.setY(velocity.getY() - template.gravity());
    }

    public void advance(double stepLength) {
        x += velocity.getX();
        y += velocity.getY();
        z += velocity.getZ();
        distanceTravelled += stepLength;
        ticksLived++;
    }

    public boolean isExpired() {
        return ticksLived >= template.maxLifetimeTicks() || distanceTravelled >= maxDistance;
    }
}
