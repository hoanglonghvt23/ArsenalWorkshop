package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.template.AbstractTemplateLoader;
import me.model.arsenalWorkshop.template.factory.MagazineTemplateFactory;
import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import org.bukkit.configuration.file.FileConfiguration;

public final class MagazineTemplateLoader extends AbstractTemplateLoader<MagazineTemplate> {
    public MagazineTemplateLoader(FileConfiguration configuration, MagazineRegistry registry, MagazineTemplateFactory factory) {
        super(configuration, registry, factory);
    }
}