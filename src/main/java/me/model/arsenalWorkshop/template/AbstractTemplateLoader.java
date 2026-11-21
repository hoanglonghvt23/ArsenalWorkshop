package me.model.arsenalWorkshop.template;

import me.model.arsenalWorkshop.registry.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public abstract class AbstractTemplateLoader<T extends Template> {

    protected final FileConfiguration configuration;
    protected final Registry<T> registry;
    protected final TemplateFactory<T> factory;

    protected AbstractTemplateLoader(FileConfiguration configuration, Registry<T> registry, TemplateFactory<T> factory) {
        this.configuration = configuration;
        this.registry = registry;
        this.factory = factory;
    }

    public void load() {
        registry.clear();

        for (String id : configuration.getKeys(false)) {
            ConfigurationSection section = configuration.getConfigurationSection(id);

            if (section == null) {
                continue;
            }

            T template = factory.create(id, section);
            registry.register(template);
        }
    }
}