package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.ammunition.template.AmmunitionTemplate;
import me.model.arsenalWorkshop.registry.AmmunitionRegistry;
import me.model.arsenalWorkshop.template.AbstractTemplateLoader;
import me.model.arsenalWorkshop.template.factory.AmmunitionTemplateFactory;
import org.bukkit.configuration.file.FileConfiguration;

public final class AmmunitionTemplateLoader extends AbstractTemplateLoader<AmmunitionTemplate> {

    public AmmunitionTemplateLoader(FileConfiguration configuration, AmmunitionRegistry registry, AmmunitionTemplateFactory factory) {
        super(configuration, registry, factory);
    }
}