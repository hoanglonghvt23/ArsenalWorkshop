package me.model.arsenalWorkshop.airsupport.runtime;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;

import java.util.Objects;
import java.util.UUID;

/**
 * Tracks an air-dropped bomb. The physics and detonation state lives in the Explosive module's
 * {@code ExplosiveRuntime}; this only references it by ID so the chunk ticket and the trail can be managed.
 */
public final class BombOperation {
    private final UUID explosiveRuntimeId;
    private final UUID worldId;
    private final int chunkX;
    private final int chunkZ;
    private final AirSupportSettings.Trail trail;

    private int trailTicks;
    private int ageTicks;

    public BombOperation(UUID explosiveRuntimeId, UUID worldId, int chunkX, int chunkZ, AirSupportSettings.Trail trail) {
        this.explosiveRuntimeId = Objects.requireNonNull(explosiveRuntimeId, "explosiveRuntimeId");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.trail = Objects.requireNonNull(trail, "trail");
    }

    public UUID getExplosiveRuntimeId() {
        return explosiveRuntimeId;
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
