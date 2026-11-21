package me.model.arsenalWorkshop.explosive.data;

import java.util.Objects;
import java.util.UUID;

public abstract class PersistentEffectRuntime {
    private final UUID runtimeId;
    private final UUID worldId;

    private final double x;
    private final double y;
    private final double z;

    private final int durationTicks;
    private int elapsedTicks;
    private boolean cancelled;

    protected PersistentEffectRuntime(UUID worldId, double x, double y, double z, int durationTicks) {
        this.runtimeId = UUID.randomUUID();
        this.worldId = Objects.requireNonNull(worldId, "worldId");

        if (durationTicks <= 0) throw new IllegalArgumentException("durationTicks must be > 0");

        this.x = x;
        this.y = y;
        this.z = z;
        this.durationTicks = durationTicks;
    }

    public UUID getRuntimeId() {
        return runtimeId;
    }

    public UUID getWorldId() {
        return worldId;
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

    public int getDurationTicks() {
        return durationTicks;
    }

    public int getElapsedTicks() {
        return elapsedTicks;
    }

    public int getRemainingTicks() {
        return Math.max(0, durationTicks - elapsedTicks);
    }

    public void advance(int ticks) {
        if (ticks <= 0 || cancelled) return;
        elapsedTicks = Math.min(durationTicks, elapsedTicks + ticks);
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public boolean isExpired() {
        return cancelled || elapsedTicks >= durationTicks;
    }
}