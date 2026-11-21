package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.armor.template.ArmorTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.stream.Stream;

public final class ArmorRegistry extends AbstractRegistry<ArmorTemplate> {

    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<ArmorTemplate> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<ArmorTemplate> stream() {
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
