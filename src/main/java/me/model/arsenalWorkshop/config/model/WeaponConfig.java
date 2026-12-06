package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;
import java.util.Set;

public final class WeaponConfig extends AbstractConfig {
    /** Weapon skin mappings live inside the weapon directory but are not weapon definitions. */
    public static final String SKINS_FILE = "skins/weapon_skins.yml";

    private List<YamlConfiguration> configurations;
    public WeaponConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "weapon";
    }

    @Override
    public void load() {
        configurations = loader.loadDirectory(getFileName(), Set.of("skins.yml"));
    }

    @Override
    public void reload() {
        load();
    }

    @Override
    public void save() {
    }

    public List<YamlConfiguration> getConfigurations() {
        if (configurations == null) {
            throw new IllegalStateException("Weapon configurations have not been loaded.");
        }

        return configurations;
    }

}