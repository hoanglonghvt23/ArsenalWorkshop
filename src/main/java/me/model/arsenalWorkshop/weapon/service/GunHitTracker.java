package me.model.arsenalWorkshop.weapon.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Remembers which weapon is dealing damage to a victim for the duration of that damage call, so the
 * death listener can tell a gun kill apart from other deaths. Entries exist only while the damage
 * call is running and are always removed afterwards.
 */
public final class GunHitTracker {
    public record GunHit(UUID shooterId, String weaponName) {
    }

    private final Map<UUID, GunHit> active = new HashMap<>();

    public void begin(UUID victimId, GunHit hit) {
        active.put(Objects.requireNonNull(victimId, "victimId"), Objects.requireNonNull(hit, "hit"));
    }

    public void end(UUID victimId) {
        active.remove(Objects.requireNonNull(victimId, "victimId"));
    }

    public GunHit get(UUID victimId) {
        return active.get(Objects.requireNonNull(victimId, "victimId"));
    }

    public void clear() {
        active.clear();
    }
}
