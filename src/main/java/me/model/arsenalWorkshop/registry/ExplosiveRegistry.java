package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.stream.Stream;

public final class ExplosiveRegistry extends AbstractRegistry<ExplosiveTemplate> {

    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<ExplosiveTemplate> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<ExplosiveTemplate> stream() {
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