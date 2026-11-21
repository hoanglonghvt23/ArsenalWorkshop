package me.model.arsenalWorkshop.core.command;

import me.model.arsenalWorkshop.ArsenalWorkshop;

import org.bukkit.command.CommandExecutor;
import org.bukkit.command.TabCompleter;

public class CommandManager {
    private final ArsenalWorkshop plugin;
    public CommandManager(ArsenalWorkshop plugin) {
        this.plugin = plugin;
    }
    public void registerCommand(String command, CommandExecutor executor) {
        if (plugin.getCommand(command) == null) {
            throw new IllegalArgumentException("Command not found in plugin.yml: " + command);
        }

        plugin.getCommand(command).setExecutor(executor);

    }
    public void registerCommand(String command, CommandExecutor executor, TabCompleter completer) {
        registerCommand(command, executor);
        plugin.getCommand(command).setTabCompleter(completer);

    }
}
