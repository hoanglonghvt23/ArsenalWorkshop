package me.model.arsenalWorkshop.weapon;

import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WeaponRuntimeManager {
    private final Map<UUID, WeaponRuntime> runtimes = new HashMap<>();
    public WeaponRuntime create(UUID playerId, WeaponTemplate template, MagazineRuntime magazine) {
        WeaponRuntime runtime = new WeaponRuntime(template, magazine);
        runtimes.put(playerId, runtime);
        return runtime;
    }

    public WeaponRuntime get(UUID playerId) {
        return runtimes.get(playerId);
    }

    public boolean has(UUID playerId) {
        return runtimes.containsKey(playerId);
    }

    public void remove(UUID playerId) {
        WeaponRuntime runtime = runtimes.remove(playerId);

        if (runtime != null) {
            runtime.cancelReloadTask();
        }
    }

    public void clear() {
        runtimes.values().forEach(WeaponRuntime::cancelReloadTask);
        runtimes.clear();
    }
}