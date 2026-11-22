package me.model.arsenalWorkshop.airsupport.runtime;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One accepted air strike: a schedule of bomb launches plus the bombs currently in flight. It counts as a single
 * active operation however many bombs it drops, and keeps the target chunk loaded until its last bomb is gone.
 * Holds only identifiers and numbers, never Bukkit objects.
 */
public final class StrikeOperation {

    /** One planned bomb: dropped {@code delayTicks} after the strike started, above block column x/z. */
    public record Launch(int delayTicks, int x, int z) {
    }

    private final UUID id = UUID.randomUUID();
    private final AirSupportSettings.Strike strike;
    private final UUID ownerId;
    private final UUID worldId;
    private final int targetX;
    private final int targetY;
    private final int targetZ;
    private final List<Launch> launches;
    private final Set<UUID> bombIds = new HashSet<>();

    private int next;
    private int elapsedTicks;

    public StrikeOperation(AirSupportSettings.Strike strike, UUID ownerId, UUID worldId, int targetX, int targetY, int targetZ, List<Launch> launches) {
        this.strike = Objects.requireNonNull(strike, "strike");
        this.ownerId = ownerId;
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;
        this.launches = List.copyOf(launches);
    }

    public UUID getId() {
        return id;
    }

    public AirSupportSettings.Strike getStrike() {
        return strike;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getTargetX() {
        return targetX;
    }

    public int getTargetY() {
        return targetY;
    }

    public int getTargetZ() {
        return targetZ;
    }

    public Set<UUID> getBombIds() {
        return bombIds;
    }

    public void advance(int ticks) {
        elapsedTicks += ticks;
    }

    /** @return the next launch that is due, or null when none is due yet (or all were launched). */
    public Launch pollDue() {
        if (next >= launches.size()) return null;

        Launch launch = launches.get(next);
        if (launch.delayTicks() > elapsedTicks) return null;

        next++;
        return launch;
    }

    public boolean allLaunched() {
        return next >= launches.size();
    }

    public int getLaunchCount() {
        return launches.size();
    }
}
