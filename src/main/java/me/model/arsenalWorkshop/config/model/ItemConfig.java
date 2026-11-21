package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class ItemConfig extends AbstractConfig {
    public ItemConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return WeaponConfig.SKINS_FILE;
    }

}