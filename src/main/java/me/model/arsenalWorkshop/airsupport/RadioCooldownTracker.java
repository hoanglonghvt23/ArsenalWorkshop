package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-player, per-radio cooldowns keyed by UUID. Entries are purged once expired so memory stays bounded.
 */
public final class RadioCooldownTracker {
    private final Map<AirSupportType, Map<UUID, Long>> expiries = new EnumMap<>(AirSupportType.class);

    public RadioCooldownTracker() {
        for (AirSupportType type : AirSupportType.values()) expiries.put(type, new HashMap<>());
    }

    public void start(UUID playerId, AirSupportType type, int cooldownSeconds) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(type, "type");

        if (cooldownSeconds <= 0) return;

        expiries.get(type).put(playerId, System.currentTimeMillis() + cooldownSeconds * 1000L);
    }

    /** @return remaining whole seconds (rounded up), or 0 when the player is not on cooldown. */
    public int remainingSeconds(UUID playerId, AirSupportType type) {
        Long expiry = expiries.get(type).get(playerId);
        if (expiry == null) return 0;

        long remainingMillis = expiry - System.currentTimeMillis();

        if (remainingMillis <= 0) {
            expiries.get(type).remove(playerId);
            return 0;
        }

        return (int) ((remainingMillis + 999L) / 1000L);
    }

    public void purgeExpired() {
        long now = System.currentTimeMillis();
        for (Map<UUID, Long> map : expiries.values()) map.values().removeIf(expiry -> expiry <= now);
    }

    public void clear() {
        for (Map<UUID, Long> map : expiries.values()) map.clear();
    }
}
