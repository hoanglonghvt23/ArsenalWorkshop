package me.model.arsenalWorkshop.explosive;

import me.model.arsenalWorkshop.explosive.data.PersistentEffectRuntime;

import java.util.*;

public final class ActivePersistentEffectRegistry {
    private final Map<UUID, PersistentEffectRuntime> runtimes = new LinkedHashMap<>();

    public void register(PersistentEffectRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");

        PersistentEffectRuntime previous = runtimes.putIfAbsent(runtime.getRuntimeId(), runtime);
        if (previous != null) throw new IllegalArgumentException("Persistent effect already registered: " + runtime.getRuntimeId());
    }

    public Collection<PersistentEffectRuntime> values() {
        return Collections.unmodifiableCollection(runtimes.values());
    }

    public void removeExpired() {
        runtimes.values().removeIf(PersistentEffectRuntime::isExpired);
    }

    public int size() {
        return runtimes.size();
    }

    public boolean isEmpty() {
        return runtimes.isEmpty();
    }

    public void clear() {
        runtimes.clear();
    }
}