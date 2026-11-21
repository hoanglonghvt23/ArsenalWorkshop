package me.model.arsenalWorkshop.airsupport.runtime;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Single source of truth for every in-flight AirSupport operation. Main-thread only.
 */
public final class ActiveAirSupportRegistry {
    private final Map<UUID, PendingAirSupport> pending = new LinkedHashMap<>();
    private final Map<UUID, SupplyDropRuntime> drops = new LinkedHashMap<>();
    private final Map<UUID, BombOperation> bombs = new LinkedHashMap<>();
    private final Map<BlockKey, UUID> chestIndex = new LinkedHashMap<>();

    public void addPending(PendingAirSupport operation) {
        Objects.requireNonNull(operation, "operation");
        if (pending.putIfAbsent(operation.getId(), operation) != null) throw new IllegalArgumentException("Pending operation already registered: " + operation.getId());
    }

    public void removePending(UUID id) {
        pending.remove(id);
    }

    public Collection<PendingAirSupport> pending() {
        return Collections.unmodifiableCollection(pending.values());
    }

    public void addDrop(SupplyDropRuntime drop) {
        Objects.requireNonNull(drop, "drop");
        if (drops.putIfAbsent(drop.getId(), drop) != null) throw new IllegalArgumentException("Supply drop already registered: " + drop.getId());
    }

    public SupplyDropRuntime removeDrop(UUID id) {
        SupplyDropRuntime drop = drops.remove(id);
        if (drop != null) chestIndex.values().removeIf(id::equals);
        return drop;
    }

    public SupplyDropRuntime getDrop(UUID id) {
        return drops.get(id);
    }

    public Collection<SupplyDropRuntime> drops() {
        return Collections.unmodifiableCollection(drops.values());
    }

    public void indexChest(BlockKey key, UUID dropId) {
        chestIndex.put(key, dropId);
    }

    public SupplyDropRuntime getDropAt(BlockKey key) {
        UUID dropId = chestIndex.get(key);
        return dropId == null ? null : drops.get(dropId);
    }

    public void addBomb(BombOperation bomb) {
        Objects.requireNonNull(bomb, "bomb");
        if (bombs.putIfAbsent(bomb.getExplosiveRuntimeId(), bomb) != null) throw new IllegalArgumentException("Bomb already registered: " + bomb.getExplosiveRuntimeId());
    }

    public void removeBomb(UUID explosiveRuntimeId) {
        bombs.remove(explosiveRuntimeId);
    }

    public Collection<BombOperation> bombs() {
        return Collections.unmodifiableCollection(bombs.values());
    }

    /** Operations that count against the configured active limit. */
    public int activeCount() {
        return pending.size() + drops.size() + bombs.size();
    }

    public void clear() {
        pending.clear();
        drops.clear();
        bombs.clear();
        chestIndex.clear();
    }
}
