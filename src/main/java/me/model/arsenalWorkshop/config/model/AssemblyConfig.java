package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class AssemblyConfig extends AbstractConfig {
    public AssemblyConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "gameplay/assembly.yml";
    }
}
