package me.model.arsenalWorkshop.explosive;

import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;

import java.util.*;

public final class ActiveExplosiveRegistry {
    private final Map<UUID, ExplosiveRuntime> runtimes = new LinkedHashMap<>();

    public void register(ExplosiveRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");

        if (runtime.isTerminal()) {
            throw new IllegalArgumentException("Cannot register terminal explosive runtime: " + runtime.getRuntimeId());
        }

        ExplosiveRuntime previous = runtimes.putIfAbsent(runtime.getRuntimeId(), runtime);
        if (previous != null) throw new IllegalArgumentException("Explosive runtime already registered: " + runtime.getRuntimeId());
    }

    public ExplosiveRuntime get(UUID runtimeId) {
        Objects.requireNonNull(runtimeId, "runtimeId");
        return runtimes.get(runtimeId);
    }

    public ExplosiveRuntime unregister(UUID runtimeId) {
        Objects.requireNonNull(runtimeId, "runtimeId");
        return runtimes.remove(runtimeId);
    }

    public boolean contains(UUID runtimeId) {
        Objects.requireNonNull(runtimeId, "runtimeId");
        return runtimes.containsKey(runtimeId);
    }

    public Collection<ExplosiveRuntime> values() {
        return Collections.unmodifiableCollection(runtimes.values());
    }

    public int size() {
        return runtimes.size();
    }

    public boolean isEmpty() {
        return runtimes.isEmpty();
    }

    public void removeTerminal() {
        runtimes.values().removeIf(ExplosiveRuntime::isTerminal);
    }

    public void clear() {
        runtimes.clear();
    }
}