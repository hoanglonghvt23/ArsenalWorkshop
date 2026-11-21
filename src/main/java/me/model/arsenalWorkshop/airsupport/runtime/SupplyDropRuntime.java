package me.model.arsenalWorkshop.airsupport.runtime;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;

import java.util.Objects;
import java.util.UUID;

/**
 * Runtime state of one supply drop. Carries immutable snapshots of its definition and fall parameters
 * so a config reload cannot change a drop that is already in flight.
 */
public final class SupplyDropRuntime {
    private static final int FORCE_CHECK = Integer.MAX_VALUE / 2;

    private final UUID id = UUID.randomUUID();
    private final SupplyDropDefinition definition;
    private final UUID worldId;
    private final int x;
    private final int landingY;
    private final int z;
    private final UUID visualEntityId;
    private final double fallSpeed;
    private final AirSupportSettings.Trail trail;
    private final int chestCheckTicks;

    private double currentY;
    private int trailTicks;
    private int checkTicks;
    private boolean ticketHeld = true;
    private SupplyDropState state = SupplyDropState.FALLING;

    public SupplyDropRuntime(
            SupplyDropDefinition definition,
            UUID worldId,
            int x,
            int landingY,
            int z,
            double startY,
            UUID visualEntityId,
            double fallSpeed,
            AirSupportSettings.Trail trail,
            int chestCheckTicks
    ) {
        this.definition = Objects.requireNonNull(definition, "definition");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.x = x;
        this.landingY = landingY;
        this.z = z;
        this.currentY = startY;
        this.visualEntityId = Objects.requireNonNull(visualEntityId, "visualEntityId");
        this.fallSpeed = fallSpeed;
        this.trail = Objects.requireNonNull(trail, "trail");
        this.chestCheckTicks = chestCheckTicks;
    }

    public UUID getId() {
        return id;
    }

    public SupplyDropDefinition getDefinition() {
        return definition;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getX() {
        return x;
    }

    public int getLandingY() {
        return landingY;
    }

    public int getZ() {
        return z;
    }

    public UUID getVisualEntityId() {
        return visualEntityId;
    }

    public double getFallSpeed() {
        return fallSpeed;
    }

    public AirSupportSettings.Trail getTrail() {
        return trail;
    }

    public double getCurrentY() {
        return currentY;
    }

    public void setCurrentY(double currentY) {
        this.currentY = currentY;
    }

    public SupplyDropState getState() {
        return state;
    }

    public boolean isFalling() {
        return state == SupplyDropState.FALLING;
    }

    /** @return true only for the single call that performs the FALLING to LANDED transition. */
    public boolean markLanded() {
        if (state != SupplyDropState.FALLING) return false;
        state = SupplyDropState.LANDED;
        return true;
    }

    public void markRemoved() {
        state = SupplyDropState.REMOVED;
    }

    public boolean isRemoved() {
        return state == SupplyDropState.REMOVED;
    }

    /** @return true exactly once, so the chunk ticket is released a single time. */
    public boolean releaseTicket() {
        if (!ticketHeld) return false;
        ticketHeld = false;
        return true;
    }

    /** @return true when the accumulated time reached the interval, and resets the accumulator. */
    public boolean advanceTrail(int ticks) {
        trailTicks += ticks;
        if (trailTicks < trail.intervalTicks()) return false;
        trailTicks = 0;
        return true;
    }

    /** @return true when the accumulated time reached the check interval, and resets the accumulator. */
    public boolean advanceCheck(int ticks) {
        checkTicks += ticks;
        if (checkTicks < chestCheckTicks) return false;
        checkTicks = 0;
        return true;
    }

    /** Makes the next chest check run on the next tick (for example after the chest was closed). */
    public void requestCheck() {
        checkTicks = FORCE_CHECK;
    }
}
