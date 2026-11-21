package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.template.Template;
import org.bukkit.Bukkit;

import java.util.LinkedHashMap;
import java.util.Map;

public abstract class AbstractRegistry<T extends Template> implements Registry<T> {
    private final Map<String, T> registry;
    protected AbstractRegistry() {
        this.registry = new LinkedHashMap<>();
    }
    @Override
    public void register(T value) {
        String id = value.getId();
        if (registry.containsKey(id)) {
            Bukkit.getLogger().warning("Duplicated id: " + id);
        }
        registry.put(id, value);
    }
    @Override
    public T get(String id) {
        return registry.get(id);
    }
    @Override
    public boolean contains(String id) {
        return registry.containsKey(id);
    }
    @Override
    public void unregister(String id) {
        registry.remove(id);
    }
    protected final Map<String, T> getRegistry() {
        return registry;
    }
}
