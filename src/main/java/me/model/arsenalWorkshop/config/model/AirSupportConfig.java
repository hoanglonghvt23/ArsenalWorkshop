package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class AirSupportConfig extends AbstractConfig {
    public AirSupportConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "airsupport/airsupport.yml";
    }
}
