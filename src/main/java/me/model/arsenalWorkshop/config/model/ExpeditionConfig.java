package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class ExpeditionConfig extends AbstractConfig {
    public ExpeditionConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "gameplay/expedition.yml";
    }
}
