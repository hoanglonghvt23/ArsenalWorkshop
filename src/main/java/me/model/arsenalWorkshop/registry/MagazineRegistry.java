package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.magazine.MagazineTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.stream.Stream;

public final class MagazineRegistry extends AbstractRegistry<MagazineTemplate> {
    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<MagazineTemplate> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<MagazineTemplate> stream() {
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