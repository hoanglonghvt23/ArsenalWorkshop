package me.model.arsenalWorkshop.core.event;

import me.model.arsenalWorkshop.ArsenalWorkshop;

import org.bukkit.event.Listener;

public class EventManager {
    private final ArsenalWorkshop plugin;
    public EventManager(ArsenalWorkshop plugin) {
        this.plugin = plugin;
    }
    public void registerListener(Listener listener) {
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }
}