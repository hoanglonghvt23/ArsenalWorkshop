package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class MagazineConfig extends AbstractConfig {

    public MagazineConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "ammo/magazine.yml";
    }

}