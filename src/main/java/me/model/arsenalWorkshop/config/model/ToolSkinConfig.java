package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;

public final class ToolSkinConfig extends AbstractConfig {
    public ToolSkinConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "skins/tool_skins.yml";
    }
}
