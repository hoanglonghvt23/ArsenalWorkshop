package me.model.arsenalWorkshop.config.loader;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class ConfigLoader {
    private final ArsenalWorkshop plugin;
    public ConfigLoader(ArsenalWorkshop plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public File getFile(String name) {
        File file = new File(plugin.getDataFolder(), name);

        if (!file.exists()) {
            file.getParentFile().mkdirs();
            plugin.saveResource(name, false);
        }

        return file;
    }

    public FileConfiguration load(File file) {
        return YamlConfiguration.loadConfiguration(file);
    }

    public void save(File file, FileConfiguration configuration) {
        try {
            configuration.save(file);
        } catch (IOException exception) {
            throw new ConfigException("Cannot save " + file.getName(), exception);
        }
    }

    public List<YamlConfiguration> loadDirectory(String directoryName) {
        return loadDirectory(directoryName, Set.of());
    }

    public List<YamlConfiguration> loadDirectory(String directoryName, Set<String> excludedFileNames) {
        File directory = new File(plugin.getDataFolder(), directoryName);

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create config directory: " + directoryName);
        }

        File[] files = directory.listFiles((dir, name) -> name.endsWith(".yml") && !excludedFileNames.contains(name));

        if (files == null) {
            return List.of();
        }

        return Arrays.stream(files).map(YamlConfiguration::loadConfiguration).toList();
    }

}