package me.model.arsenalWorkshop.config.loader;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class ConfigRegistry {
    private final Map<Class<? extends ConfigFile>, ConfigFile> configs = new LinkedHashMap<>();

    public void register(ConfigFile config) {
        Objects.requireNonNull(config, "config");

        Class<? extends ConfigFile> type = config.getClass();

        if (configs.containsKey(type)) {
            throw new ConfigException("Duplicated config: " + type.getSimpleName());
        }

        configs.put(type, config);
    }

    public <T extends ConfigFile> T get(Class<T> type) {
        ConfigFile config = configs.get(type);

        if (config == null) {
            return null;
        }

        return type.cast(config);
    }

    public Collection<ConfigFile> getAll() {
        return configs.values();
    }

}