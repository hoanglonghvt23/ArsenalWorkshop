package me.model.arsenalWorkshop.medical;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Item ids of the medical items (ItemsAdder or {@code minecraft:} ids) and the master switch {@code enabled}: while it is
 * false nothing causes bleeding or fractures and no medical item works. All numbers are constants in {@link MedicalService}.
 */
public record MedicalSettings(boolean enabled, String firstAid, String bandage, String medkit, String hemostatic) {

    public static MedicalSettings load(FileConfiguration configuration) {
        return new MedicalSettings(
                configuration.getBoolean("enabled", true),
                id(configuration, "items.first_aid", "arsenal:carfak_medkit"),
                id(configuration, "items.bandage", "arsenal:bandages"),
                id(configuration, "items.medkit", "arsenal:ai2_medkit"),
                id(configuration, "items.hemostatic", "arsenal:hemostatic"));
    }

    private static String id(FileConfiguration configuration, String path, String fallback) {
        String value = configuration.getString(path, fallback);
        if (value == null || !value.contains(":")) throw new ConfigException("gameplay/medical.yml: " + path + " must be a namespaced item id.");
        return value;
    }
}
