package me.model.arsenalWorkshop.config.loader;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Set;

public final class ConfigLoader {
    private final ArsenalWorkshop plugin;
    public ConfigLoader(ArsenalWorkshop plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * New location -> old location of config files that were moved into folders. A server that still has the
     * old file gets it moved over (kept as is) instead of a fresh default copy.
     */
    private static final Map<String, String> LEGACY_LOCATIONS = Map.of(
            "airsupport/airsupport.yml", "airsupport.yml",
            "explosive/explosive.yml", "explosive.yml",
            "ammo/magazine.yml", "magazine.yml",
            "gameplay/medical.yml", "medical.yml",
            "gameplay/repair.yml", "repair.yml",
            "skins/tool_skins.yml", "toolskin.yml",
            "skins/weapon_skins.yml", "weapon/skins.yml"
    );

    public File getFile(String name) {
        File file = new File(plugin.getDataFolder(), name);

        if (!file.exists()) migrateLegacy(name, file);

        if (!file.exists()) {
            file.getParentFile().mkdirs();
            plugin.saveResource(name, false);
        }

        return file;
    }

    private void migrateLegacy(String name, File target) {
        String legacyName = LEGACY_LOCATIONS.get(name);
        if (legacyName == null) return;

        File legacy = new File(plugin.getDataFolder(), legacyName);
        if (!legacy.isFile()) return;

        try {
            target.getParentFile().mkdirs();
            Files.move(legacy.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
            plugin.getLogger().info("Moved config " + legacyName + " to " + name + ".");
        } catch (IOException exception) {
            throw new ConfigException("Cannot move " + legacyName + " to " + name, exception);
        }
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