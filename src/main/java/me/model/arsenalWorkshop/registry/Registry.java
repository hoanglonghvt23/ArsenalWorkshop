package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.template.Template;

import java.util.Collection;
import java.util.stream.Stream;

public interface Registry<T extends Template> {

    void register(T value);

    T get(String id);

    boolean contains(String id);

    void unregister(String id);

    void clear();

    Collection<T> values();

    Stream<T> stream();

    int size();

    boolean isEmpty();
}