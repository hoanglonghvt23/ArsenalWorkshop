package me.model.arsenalWorkshop.config.model;
import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class ExplosiveConfig extends AbstractConfig {
    public ExplosiveConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "explosive/explosive.yml";
    }
}