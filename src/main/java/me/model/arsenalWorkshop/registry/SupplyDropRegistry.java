package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;

import java.util.Collection;
import java.util.Collections;
import java.util.stream.Stream;

public final class SupplyDropRegistry extends AbstractRegistry<SupplyDropDefinition> {

    @Override
    public void clear() {
        getRegistry().clear();
    }

    @Override
    public Collection<SupplyDropDefinition> values() {
        return Collections.unmodifiableCollection(getRegistry().values());
    }

    @Override
    public Stream<SupplyDropDefinition> stream() {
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
