package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;

import java.util.*;
import java.util.stream.Stream;

public final class WeaponItemRegistry extends AbstractRegistry<WeaponItemMapping> {
    private final Map<String, List<WeaponItemMapping>> byWeaponId = new HashMap<>();

    public void rebuildIndexes() {
        byWeaponId.clear();
        for (WeaponItemMapping mapping : getRegistry().values()) {
            byWeaponId.computeIfAbsent(mapping.getWeaponId(), ignored -> new ArrayList<>()).add(mapping);
        }
    }

    public List<WeaponItemMapping> getByWeaponId(String weaponId) {
        List<WeaponItemMapping> mappings = byWeaponId.get(weaponId);
        if (mappings == null) return List.of();
        return List.copyOf(mappings);
    }

    public Optional<WeaponItemMapping> getDefaultSkin(String weaponId) {
        List<WeaponItemMapping> mappings = byWeaponId.get(weaponId);
        if (mappings == null) return Optional.empty();

        return mappings.stream().filter(WeaponItemMapping::isDefaultSkin).findFirst();
    }

    public List<WeaponItemMapping> getUnlockableSkins(String weaponId) {
        List<WeaponItemMapping> mappings = byWeaponId.get(weaponId);
        if (mappings == null) return List.of();

        return mappings.stream().filter(mapping -> !mapping.isDefaultSkin()).toList();
    }

    public void validateDefaults() {
        for (Map.Entry<String, List<WeaponItemMapping>> entry : byWeaponId.entrySet()) {
            String weaponId = entry.getKey();
            long defaultCount = entry.getValue().stream().filter(WeaponItemMapping::isDefaultSkin).count();
            if (defaultCount == 0) {
                throw new IllegalStateException("Weapon '" + weaponId + "' has no default skin.");
            }
            if (defaultCount > 1) {
                throw new IllegalStateException("Weapon '" + weaponId + "' has multiple default skins.");
            }
        }
    }

    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<WeaponItemMapping> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<WeaponItemMapping> stream() {
        return values().stream();
    }

    @Override
    public int size() {
        return values().size();
    }

    @Override
    public boolean isEmpty() {
        return values().isEmpty();
    }

}