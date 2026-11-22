package me.model.arsenalWorkshop.airsupport.runtime;

import me.model.arsenalWorkshop.airsupport.data.AirSupportType;

import java.util.Objects;
import java.util.UUID;

/**
 * An accepted request that is still in its warning countdown. Holds only stable identifiers, never Bukkit objects.
 * {@code targetId} is the supply drop definition id or the strike id.
 */
public final class PendingAirSupport {
    private final UUID id = UUID.randomUUID();
    private final AirSupportType type;
    private final UUID ownerId;
    private final UUID worldId;
    private final int x;
    private final int y;
    private final int z;
    private final String targetId;
    private final double headingRadians;

    private int remainingTicks;

    public PendingAirSupport(AirSupportType type, UUID ownerId, UUID worldId, int x, int y, int z, String targetId, double headingRadians, int warningTicks) {
        this.type = Objects.requireNonNull(type, "type");
        this.ownerId = ownerId;
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.x = x;
        this.y = y;
        this.z = z;
        this.targetId = targetId;
        this.headingRadians = headingRadians;
        this.remainingTicks = Math.max(0, warningTicks);
    }

    public UUID getId() {
        return id;
    }

    public AirSupportType getType() {
        return type;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public String getTargetId() {
        return targetId;
    }

    /** Direction (angle in the XZ plane) the strike travels in; only used by directional patterns such as CARPET. */
    public double getHeadingRadians() {
        return headingRadians;
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    /** @return true once the countdown has finished. */
    public boolean advance(int ticks) {
        remainingTicks = Math.max(0, remainingTicks - ticks);
        return remainingTicks == 0;
    }
}
