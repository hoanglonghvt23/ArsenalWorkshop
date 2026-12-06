package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class MedicalConfig extends AbstractConfig {
    public MedicalConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "gameplay/medical.yml";
    }
}
