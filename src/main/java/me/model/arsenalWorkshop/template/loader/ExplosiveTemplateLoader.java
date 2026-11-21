package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.template.AbstractTemplateLoader;
import me.model.arsenalWorkshop.template.factory.ExplosiveTemplateFactory;
import org.bukkit.configuration.file.FileConfiguration;

public final class ExplosiveTemplateLoader extends AbstractTemplateLoader<ExplosiveTemplate> {

    public ExplosiveTemplateLoader(FileConfiguration configuration, ExplosiveRegistry registry, ExplosiveTemplateFactory factory) {
        super(configuration, registry, factory);
    }
}