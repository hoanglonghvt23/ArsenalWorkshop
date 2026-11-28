package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.workshop.data.WorkshopCategoryTemplate;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Objects;

public final class WorkshopCategoryFactory {
    public WorkshopCategoryTemplate create(ConfigurationSection section) {
        Objects.requireNonNull(section, "section");

        boolean enabled = section.getBoolean("enabled", true);
        String displayName = requireString(section, "display_name");
        String shortName = section.getString("short_name");
        String icon = requireString(section, "icon");
        int slot = section.getInt("slot", -1);
        List<String> lore = section.getStringList("lore");

        return new WorkshopCategoryTemplate(enabled, displayName, shortName, icon, slot, lore);
    }

    private String requireString(ConfigurationSection section, String path) {
        String value = section.getString(path);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required property: " + section.getCurrentPath() + "." + path);
        }

        return value;
    }
}