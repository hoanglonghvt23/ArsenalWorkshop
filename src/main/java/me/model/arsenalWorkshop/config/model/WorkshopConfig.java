package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

public final class WorkshopConfig extends AbstractConfig {
    private List<YamlConfiguration> configurations;

    public WorkshopConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "workshop";
    }

    @Override
    public void load() {
        configurations = loader.loadDirectory(getFileName());
    }

    @Override
    public void reload() {
        load();
    }

    @Override
    public void save() {
    }

    public List<YamlConfiguration> getConfigurations() {
        if (configurations == null) {
            throw new IllegalStateException("Workshop configurations have not been loaded.");
        }

        return configurations;
    }
}