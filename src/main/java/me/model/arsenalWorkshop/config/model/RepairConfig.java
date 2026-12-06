package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class RepairConfig extends AbstractConfig {
    public RepairConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "gameplay/repair.yml";
    }
}
