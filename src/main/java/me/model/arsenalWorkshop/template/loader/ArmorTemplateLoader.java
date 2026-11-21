package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.registry.ArmorRegistry;
import me.model.arsenalWorkshop.template.AbstractTemplateLoader;
import me.model.arsenalWorkshop.template.factory.ArmorTemplateFactory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Loads one armor slot file into the shared registry. Unlike the other loaders it does not clear the
 * registry, because every slot file adds to the same registry; the caller clears it once beforehand.
 */
public final class ArmorTemplateLoader extends AbstractTemplateLoader<ArmorTemplate> {

    public ArmorTemplateLoader(FileConfiguration configuration, ArmorRegistry registry, ArmorTemplateFactory factory) {
        super(configuration, registry, factory);
    }

    @Override
    public void load() {
        for (String id : configuration.getKeys(false)) {
            ConfigurationSection section = configuration.getConfigurationSection(id);

            if (section == null) continue;

            registry.register(factory.create(id, section));
        }
    }
}
