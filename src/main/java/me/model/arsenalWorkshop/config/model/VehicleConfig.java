package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class VehicleConfig extends AbstractConfig {
    public VehicleConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "vehicle/vehicle.yml";
    }
}
