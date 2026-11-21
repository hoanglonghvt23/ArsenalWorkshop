package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.ammunition.template.AmmunitionTemplate;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public final class AmmunitionRegistry extends AbstractRegistry<AmmunitionTemplate> {
    @Override
    public void clear() {

    }

    @Override
    public Collection<AmmunitionTemplate> values() {
        return List.of();
    }

    @Override
    public Stream<AmmunitionTemplate> stream() {
        return Stream.empty();
    }

    @Override
    public int size() {
        return 0;
    }

    @Override
    public boolean isEmpty() {
        return false;
    }
}