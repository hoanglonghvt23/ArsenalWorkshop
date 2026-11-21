package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class AmmunitionConfig extends AbstractConfig {

    public AmmunitionConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "ammunition.yml";
    }

}