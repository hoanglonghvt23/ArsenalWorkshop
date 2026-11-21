package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.armor.type.ArmorSlot;
import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.EnumMap;
import java.util.Map;

/** Armor definitions, one file per slot inside the armor directory. */
public final class ArmorConfig extends AbstractConfig {
    private static final String DIRECTORY = "armor";

    private final Map<ArmorSlot, FileConfiguration> configurations = new EnumMap<>(ArmorSlot.class);

    public ArmorConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return DIRECTORY;
    }

    @Override
    public void load() {
        configurations.clear();

        for (ArmorSlot slot : ArmorSlot.values()) {
            configurations.put(slot, loader.load(loader.getFile(DIRECTORY + "/" + slot.getFileName())));
        }
    }

    @Override
    public void reload() {
        load();
    }

    @Override
    public void save() {
    }

    public FileConfiguration getConfiguration(ArmorSlot slot) {
        FileConfiguration configuration = configurations.get(slot);

        if (configuration == null) throw new ConfigException("Armor configuration has not been loaded: " + slot.getFileName());

        return configuration;
    }
}
