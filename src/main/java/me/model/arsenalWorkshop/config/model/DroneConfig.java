package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class DroneConfig extends AbstractConfig {
    public DroneConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "vehicle/drone.yml";
    }
}
