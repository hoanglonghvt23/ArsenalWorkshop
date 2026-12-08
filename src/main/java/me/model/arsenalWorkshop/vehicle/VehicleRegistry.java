package me.model.arsenalWorkshop.vehicle;

import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vehicle templates by id. Vehicles are optional content, so a template that references an item or an explosive
 * that does not exist is skipped with a warning instead of stopping the whole plugin (a syntax error in a
 * template still throws).
 */
public final class VehicleRegistry {
    private final Map<String, VehicleTemplate> templates = new LinkedHashMap<>();

    public void load(FileConfiguration configuration, ItemResolver itemResolver, ExplosiveRegistry explosiveRegistry) {
        templates.clear();

        for (String id : configuration.getKeys(false)) {
            ConfigurationSection section = configuration.getConfigurationSection(id);
            if (section == null) continue;

            VehicleTemplate template = VehicleTemplate.parse(id, section);

            String problem = findProblem(template, itemResolver, explosiveRegistry);
            if (problem != null) {
                Bukkit.getLogger().warning("[ArsenalWorkshop] Vehicle '" + id + "' skipped: " + problem);
                continue;
            }

            templates.put(id, template);
        }
    }

    private String findProblem(VehicleTemplate template, ItemResolver itemResolver, ExplosiveRegistry explosiveRegistry) {
        for (String itemId : template.itemIds()) {
            if (!itemResolver.exists(itemId)) return "item '" + itemId + "' does not exist.";
        }

        VehicleTemplate.Cannon cannon = template.cannon();
        if (cannon != null && !explosiveRegistry.contains(cannon.rocket().explosiveId())) {
            return "cannon.explosive '" + cannon.rocket().explosiveId() + "' is not in explosive.yml.";
        }
        return null;
    }

    public VehicleTemplate get(String id) {
        return templates.get(id);
    }

    public Collection<VehicleTemplate> values() {
        return Collections.unmodifiableCollection(templates.values());
    }
}
