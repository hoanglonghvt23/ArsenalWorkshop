package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;

import java.util.*;
import java.util.stream.Stream;

public final class WeaponRegistry extends AbstractRegistry<WeaponTemplate> {
    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<WeaponTemplate> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<WeaponTemplate> stream() {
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