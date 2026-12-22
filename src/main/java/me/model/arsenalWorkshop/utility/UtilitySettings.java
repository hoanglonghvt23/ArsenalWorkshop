package me.model.arsenalWorkshop.utility;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** gameplay/utility.yml. An item whose id does not exist in ItemsAdder is simply left out (with a warning). */
public record UtilitySettings(boolean enabled, Map<UtilityItem, String> items,
                              int flashlightRange, int flashlightViewRange,
                              int rangeFinderRange, int rangeFinderCooldownTicks,
                              int flareSeconds, double flareSpeed, int flareMaxActive,
                              int grappleRange, int grappleCooldownSeconds, double grappleSpeed, int grappleMaxSeconds,
                              int trapMaxPerPlayer, int trapArmSeconds,
                              int bearHoldSeconds, double bearDamage, double bearBleedChance,
                              String mineExplosive, boolean mineSneakSafe,
                              int pouchRows, int backpackRows) {
    public static final String PATH = "gameplay/utility.yml: ";

    public static UtilitySettings load(FileConfiguration c) {
        Map<UtilityItem, String> items = new EnumMap<>(UtilityItem.class);
        for (UtilityItem item : UtilityItem.values()) {
            String id = c.getString("items." + item.key, item.defaultId);
            if (id == null || !id.contains(":")) throw new ConfigException(PATH + "items." + item.key + " must be a namespaced item id.");
            items.put(item, id);
        }

        UtilitySettings settings = new UtilitySettings(
                c.getBoolean("enabled", true), items,
                c.getInt("flashlight.range", 14), c.getInt("flashlight.view_range", 48),
                c.getInt("range_finder.range", 500), c.getInt("range_finder.cooldown_ticks", 20),
                c.getInt("flare.seconds", 60), c.getDouble("flare.throw_speed", 1.4), c.getInt("flare.max_active", 30),
                c.getInt("grappling_hook.range", 30), c.getInt("grappling_hook.cooldown_seconds", 8),
                c.getDouble("grappling_hook.pull_speed", 1.3), c.getInt("grappling_hook.max_pull_seconds", 3),
                c.getInt("traps.max_per_player", 5), c.getInt("traps.arm_seconds", 5),
                c.getInt("bear_trap.hold_seconds", 6), c.getDouble("bear_trap.damage", 4.0), c.getDouble("bear_trap.bleed_chance", 0.6),
                c.getString("land_mine.explosive", "land_mine"), c.getBoolean("land_mine.sneak_safe", true),
                c.getInt("containers.ammo_pouch.rows", 1), c.getInt("containers.backpack.rows", 4));

        if (settings.flashlightRange < 3 || settings.flashlightRange > 40) throw new ConfigException(PATH + "flashlight.range must be 3 to 40.");
        if (settings.flashlightViewRange < 0 || settings.flashlightViewRange > 128) throw new ConfigException(PATH + "flashlight.view_range must be 0 to 128 (0 = only the holder sees the light).");
        if (settings.rangeFinderRange < 10 || settings.rangeFinderRange > 2000) throw new ConfigException(PATH + "range_finder.range must be 10 to 2000.");
        if (settings.rangeFinderCooldownTicks < 0) throw new ConfigException(PATH + "range_finder.cooldown_ticks cannot be negative.");
        if (settings.flareSeconds < 5 || settings.flareSeconds > 600) throw new ConfigException(PATH + "flare.seconds must be 5 to 600.");
        if (settings.flareSpeed <= 0 || settings.flareSpeed > 4) throw new ConfigException(PATH + "flare.throw_speed must be above 0 and at most 4.");
        if (settings.flareMaxActive < 1) throw new ConfigException(PATH + "flare.max_active must be at least 1.");
        if (settings.grappleRange < 5 || settings.grappleRange > 100) throw new ConfigException(PATH + "grappling_hook.range must be 5 to 100.");
        if (settings.grappleCooldownSeconds < 0) throw new ConfigException(PATH + "grappling_hook.cooldown_seconds cannot be negative.");
        if (settings.grappleSpeed <= 0 || settings.grappleSpeed > 3) throw new ConfigException(PATH + "grappling_hook.pull_speed must be above 0 and at most 3.");
        if (settings.grappleMaxSeconds < 1 || settings.grappleMaxSeconds > 15) throw new ConfigException(PATH + "grappling_hook.max_pull_seconds must be 1 to 15.");
        if (settings.trapMaxPerPlayer < 1 || settings.trapMaxPerPlayer > 50) throw new ConfigException(PATH + "traps.max_per_player must be 1 to 50.");
        if (settings.trapArmSeconds < 0 || settings.trapArmSeconds > 60) throw new ConfigException(PATH + "traps.arm_seconds must be 0 to 60.");
        if (settings.bearHoldSeconds < 1 || settings.bearHoldSeconds > 60) throw new ConfigException(PATH + "bear_trap.hold_seconds must be 1 to 60.");
        if (settings.bearDamage < 0) throw new ConfigException(PATH + "bear_trap.damage cannot be negative.");
        if (settings.bearBleedChance < 0 || settings.bearBleedChance > 1) throw new ConfigException(PATH + "bear_trap.bleed_chance must be 0 to 1.");
        if (settings.mineExplosive == null || settings.mineExplosive.isBlank()) throw new ConfigException(PATH + "land_mine.explosive must name an explosive from explosive/explosive.yml.");
        if (settings.pouchRows < 1 || settings.pouchRows > 6 || settings.backpackRows < 1 || settings.backpackRows > 6) {
            throw new ConfigException(PATH + "container rows must be 1 to 6.");
        }
        return settings;
    }
}
