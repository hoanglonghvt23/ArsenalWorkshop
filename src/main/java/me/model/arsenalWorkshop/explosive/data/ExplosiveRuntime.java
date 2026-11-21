package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.explosive.type.ExplosiveState;

import java.util.Objects;
import java.util.UUID;

public final class ExplosiveRuntime {

    private final UUID runtimeId;
    private final UUID ownerId;
    private final ExplosiveTemplate template;
    private final UUID worldId;
    private final UUID visualEntityId;

    private double x;
    private double y;
    private double z;

    private double velocityX;
    private double velocityY;
    private double velocityZ;

    private int remainingFuseTicks;
    private boolean grounded;
    private boolean detonateOnImpact;
    private ExplosiveState state;

    public ExplosiveRuntime(
            UUID ownerId,
            ExplosiveTemplate template,
            UUID worldId,
            UUID visualEntityId,
            double x,
            double y,
            double z,
            double velocityX,
            double velocityY,
            double velocityZ
    ) {
        this.runtimeId = UUID.randomUUID();
        this.ownerId = ownerId;
        this.template = Objects.requireNonNull(template, "template");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.visualEntityId = Objects.requireNonNull(visualEntityId, "visualEntityId");
        this.x = x;
        this.y = y;
        this.z = z;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.velocityZ = velocityZ;
        this.remainingFuseTicks = template.getFuseTicks();
        this.state = ExplosiveState.CREATED;
    }

    public UUID getRuntimeId() {
        return runtimeId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public ExplosiveTemplate getTemplate() {
        return template;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public UUID getVisualEntityId() {
        return visualEntityId;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public double getVelocityX() {
        return velocityX;
    }

    public double getVelocityY() {
        return velocityY;
    }

    public double getVelocityZ() {
        return velocityZ;
    }

    public int getRemainingFuseTicks() {
        return remainingFuseTicks;
    }

    public boolean isGrounded() {
        return grounded;
    }

    public boolean isDetonateOnImpact() {
        return detonateOnImpact;
    }

    public ExplosiveState getState() {
        return state;
    }

    public void setPosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void setVelocity(double x, double y, double z) {
        this.velocityX = x;
        this.velocityY = y;
        this.velocityZ = z;
    }

    public void setGrounded(boolean grounded) {
        this.grounded = grounded;
    }

    public void setDetonateOnImpact(boolean detonateOnImpact) {
        this.detonateOnImpact = detonateOnImpact;
    }

    public void activate() {
        requireState(ExplosiveState.CREATED);
        state = ExplosiveState.ACTIVE;
    }

    public boolean advanceFuse(int ticks) {
        if (state != ExplosiveState.ACTIVE) return false;
        if (detonateOnImpact && !grounded) return false;
        if (ticks <= 0) return remainingFuseTicks <= 0;

        remainingFuseTicks = Math.max(0, remainingFuseTicks - ticks);
        return remainingFuseTicks == 0;
    }

    public boolean isFuseExpired() {
        return remainingFuseTicks <= 0;
    }

    public void beginDetonation() {
        requireState(ExplosiveState.ACTIVE);
        state = ExplosiveState.DETONATING;
    }

    public void markDetonated() {
        requireState(ExplosiveState.DETONATING);
        state = ExplosiveState.DETONATED;
    }

    public void cancel() {
        if (isTerminal()) return;
        if (state != ExplosiveState.CREATED && state != ExplosiveState.ACTIVE) throw new IllegalStateException("Cannot cancel explosive while in state " + state);
        state = ExplosiveState.CANCELLED;
    }

    public boolean isActive() {
        return state == ExplosiveState.ACTIVE;
    }

    public boolean isTerminal() {
        return state == ExplosiveState.DETONATED || state == ExplosiveState.CANCELLED;
    }

    private void requireState(ExplosiveState expected) {
        if (state != expected) throw new IllegalStateException("Expected explosive state " + expected + " but was " + state);
    }
}