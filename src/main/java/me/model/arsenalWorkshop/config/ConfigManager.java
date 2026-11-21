package me.model.arsenalWorkshop.config;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.config.loader.ConfigFile;
import me.model.arsenalWorkshop.config.loader.ConfigRegistry;

import java.util.Objects;

public final class ConfigManager {
    private final ConfigRegistry registry;

    public ConfigManager(ConfigRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    public void register(ConfigFile config) {
        registry.register(config);
    }

    public void loadAll() {
        for (ConfigFile config : registry.getAll()) {
            config.load();
        }
    }

    @SafeVarargs
    public final void reload(Class<? extends ConfigFile>... types) {
        for (Class<? extends ConfigFile> type : types) {
            ConfigFile config = registry.get(type);

            if (config == null) {
                throw new ConfigException("Config not found: " + type.getSimpleName());
            }

            config.reload();
        }
    }

    public void reloadAll() {
        for (ConfigFile config : registry.getAll()) {
            config.reload();
        }
    }

    public <T extends ConfigFile> T get(Class<T> type) {
        return registry.get(type);
    }

}