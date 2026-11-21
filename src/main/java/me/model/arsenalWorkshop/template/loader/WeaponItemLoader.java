package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Objects;

public final class WeaponItemLoader {
    private final FileConfiguration configuration;
    private final WeaponItemRegistry registry;

    public WeaponItemLoader(FileConfiguration configuration, WeaponItemRegistry registry) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    public void load() {
        registry.clear();
        for (String itemId : configuration.getKeys(false)) {
            String path = itemId + ".";
            String weaponId = configuration.getString(path + "weapon");
            String projectileVisual = configuration.getString(path + "projectile_visual");
            if (weaponId == null || weaponId.isBlank()) {
                throw new ConfigException("Missing weapon for item mapping: " + itemId);
            }

            WeaponItemMapping mapping = WeaponItemMapping.builder()
                    .id(itemId)
                    .weaponId(weaponId)
                    .projectileVisual(projectileVisual)
                    .build();
            registry.register(mapping);
        }
    }
}