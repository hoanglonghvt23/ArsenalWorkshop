package me.model.arsenalWorkshop;

import me.model.arsenalWorkshop.core.bootstrap.Bootstrap;
import org.bukkit.plugin.java.JavaPlugin;

public final class ArsenalWorkshop extends JavaPlugin {
    private Bootstrap bootstrap;

    @Override
    public void onEnable() {
        bootstrap = new Bootstrap(this);
        bootstrap.enable();
    }

    @Override
    public void onDisable() {
        if (bootstrap != null) {
            bootstrap.disable();
        }
    }

}