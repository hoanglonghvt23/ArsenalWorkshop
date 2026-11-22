package me.model.arsenalWorkshop.airsupport.runtime;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;

import java.util.Objects;
import java.util.UUID;

/**
 * Tracks one air-dropped bomb. The physics and detonation state lives in the Explosive module's
 * {@code ExplosiveRuntime}; this only references it by ID so the chunk ticket, the trail and the optional
 * mid-air cluster release can be managed. Each bomb holds its own chunk ticket, released when it finishes.
 */
public final class BombOperation {
    private final UUID explosiveRuntimeId;
    private final UUID strikeId;
    private final UUID worldId;
    private final int chunkX;
    private final int chunkZ;
    private final AirSupportSettings.Trail trail;
    private final AirSupportSettings.Cluster cluster;
    private final double releaseY;

    private boolean released;
    private int trailTicks;
    private int ageTicks;

    public BombOperation(
            UUID explosiveRuntimeId,
            UUID strikeId,
            UUID worldId,
            int chunkX,
            int chunkZ,
            AirSupportSettings.Trail trail,
            AirSupportSettings.Cluster cluster,
            double releaseY
    ) {
        this.explosiveRuntimeId = Objects.requireNonNull(explosiveRuntimeId, "explosiveRuntimeId");
        this.strikeId = Objects.requireNonNull(strikeId, "strikeId");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.trail = Objects.requireNonNull(trail, "trail");
        this.cluster = cluster;
        this.releaseY = releaseY;
    }

    public UUID getExplosiveRuntimeId() {
        return explosiveRuntimeId;
    }

    public UUID getStrikeId() {
        return strikeId;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getChunkX() {
        return chunkX;
    }

    public int getChunkZ() {
        return chunkZ;
    }

    public AirSupportSettings.Trail getTrail() {
        return trail;
    }

    /** @return the cluster to release, or null when this bomb has none (or already released it). */
    public AirSupportSettings.Cluster getPendingCluster() {
        return released ? null : cluster;
    }

    public double getReleaseY() {
        return releaseY;
    }

    public void markReleased() {
        released = true;
    }

    public int advanceAge(int ticks) {
        ageTicks += ticks;
        return ageTicks;
    }

    public boolean advanceTrail(int ticks) {
        trailTicks += ticks;
        if (trailTicks < trail.intervalTicks()) return false;
        trailTicks = 0;
        return true;
    }
}
