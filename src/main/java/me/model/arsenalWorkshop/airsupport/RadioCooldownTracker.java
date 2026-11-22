package me.model.arsenalWorkshop.airsupport;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-player, per-radio cooldowns keyed by radio id. Entries are purged once expired so memory stays bounded.
 */
public final class RadioCooldownTracker {
    private final Map<String, Map<UUID, Long>> expiries = new HashMap<>();

    public void start(UUID playerId, String radioId, int cooldownSeconds) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(radioId, "radioId");

        if (cooldownSeconds <= 0) return;

        expiries.computeIfAbsent(radioId, key -> new HashMap<>()).put(playerId, System.currentTimeMillis() + cooldownSeconds * 1000L);
    }

    /** @return remaining whole seconds (rounded up), or 0 when the player is not on cooldown. */
    public int remainingSeconds(UUID playerId, String radioId) {
        Map<UUID, Long> map = expiries.get(radioId);
        if (map == null) return 0;

        Long expiry = map.get(playerId);
        if (expiry == null) return 0;

        long remainingMillis = expiry - System.currentTimeMillis();

        if (remainingMillis <= 0) {
            map.remove(playerId);
            return 0;
        }

        return (int) ((remainingMillis + 999L) / 1000L);
    }

    public void purgeExpired() {
        long now = System.currentTimeMillis();
        for (Map<UUID, Long> map : expiries.values()) map.values().removeIf(expiry -> expiry <= now);
        expiries.values().removeIf(Map::isEmpty);
    }

    public void clear() {
        expiries.clear();
    }
}
