package me.model.arsenalWorkshop.config.loader;

import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.util.Objects;

public abstract class AbstractConfig implements ConfigFile {
    protected final ConfigLoader loader;
    protected File file;
    protected FileConfiguration configuration;

    protected AbstractConfig(ConfigLoader loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    @Override
    public void load() {
        file = loader.getFile(getFileName());
        configuration = loader.load(file);
    }

    @Override
    public void reload() {
        if (file == null) {
            load();
            return;
        }

        configuration = loader.load(file);
    }

    @Override
    public void save() {
        if (file == null || configuration == null) {
            throw new ConfigException("Configuration has not been loaded: " + getFileName());
        }

        loader.save(file, configuration);
    }

    public FileConfiguration getConfiguration() {
        if (configuration == null) {
            throw new ConfigException("Configuration has not been loaded: " + getFileName());
        }

        return configuration;
    }

}