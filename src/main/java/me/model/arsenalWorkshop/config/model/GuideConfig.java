package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class GuideConfig extends AbstractConfig {
    public GuideConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "gameplay/guide.yml";
    }
}
