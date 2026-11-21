package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.template.AbstractTemplateLoader;
import me.model.arsenalWorkshop.template.factory.WeaponTemplateFactory;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

public final class WeaponTemplateLoader extends AbstractTemplateLoader<WeaponTemplate> {
    private final List<YamlConfiguration> configurations;
    public WeaponTemplateLoader(List<YamlConfiguration> configurations, WeaponRegistry registry, WeaponTemplateFactory factory) {
        super(null, registry, factory);
        this.configurations = List.copyOf(configurations);
    }

    @Override
    public void load() {
        registry.clear();
        for (YamlConfiguration configuration : configurations) {
            for (String id : configuration.getKeys(false)) {
                ConfigurationSection section = configuration.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                WeaponTemplate template = factory.create(id, section);
                registry.register(template);
            }
        }
    }
}