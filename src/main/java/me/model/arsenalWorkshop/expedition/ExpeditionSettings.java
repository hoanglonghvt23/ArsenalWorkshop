package me.model.arsenalWorkshop.expedition;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Settings of the expedition radio (gameplay/expedition.yml). World names are only looked up when the radio is
 * used, so the file loads even if the frontier world does not exist yet.
 */
public record ExpeditionSettings(boolean enabled, String radioItem, int cooldownSeconds, boolean starterRadio,
                                 String homeWorld, String frontierWorld, int frontierCenterX, int frontierCenterZ,
                                 int frontierRadius, int homeRadius, int waitSeconds, int maxRiders,
                                 int approachDistance, int approachHeight, int combatSeconds, int dropHeight) {

    public static ExpeditionSettings load(FileConfiguration c) {
        String radio = c.getString("radio.item", "arsenal:expedition_radio");
        if (radio == null || !radio.contains(":")) throw new ConfigException("gameplay/expedition.yml: radio.item must be a namespaced item id.");
        String home = c.getString("worlds.home", "world");
        String frontier = c.getString("worlds.frontier", "world_frontier");
        if (home == null || home.isBlank() || frontier == null || frontier.isBlank()) throw new ConfigException("gameplay/expedition.yml: worlds.home and worlds.frontier are required.");
        if (home.equals(frontier)) throw new ConfigException("gameplay/expedition.yml: worlds.home and worlds.frontier must differ.");

        ExpeditionSettings settings = new ExpeditionSettings(
                c.getBoolean("enabled", true), radio,
                c.getInt("radio.cooldown_seconds", 120), c.getBoolean("radio.starter", true),
                home, frontier,
                c.getInt("frontier.center_x", 0), c.getInt("frontier.center_z", 0), c.getInt("frontier.radius", 500),
                c.getInt("home.radius", 40),
                c.getInt("ferry.wait_seconds", 20), c.getInt("ferry.max_riders", 4),
                c.getInt("ferry.approach_distance", 48), c.getInt("ferry.approach_height", 25),
                c.getInt("conditions.combat_seconds", 10), c.getInt("drop.height_above_ground", 150));

        if (settings.cooldownSeconds < 0) throw new ConfigException("gameplay/expedition.yml: radio.cooldown_seconds cannot be negative.");
        if (settings.frontierRadius < 1 || settings.homeRadius < 1) throw new ConfigException("gameplay/expedition.yml: radii must be at least 1.");
        if (settings.waitSeconds < 3 || settings.waitSeconds > 120) throw new ConfigException("gameplay/expedition.yml: ferry.wait_seconds must be 3 to 120.");
        if (settings.maxRiders < 1 || settings.maxRiders > 4) throw new ConfigException("gameplay/expedition.yml: ferry.max_riders must be 1 to 4 (the happy ghast seats 4).");
        if (settings.approachDistance < 16 || settings.approachDistance > 96) throw new ConfigException("gameplay/expedition.yml: ferry.approach_distance must be 16 to 96.");
        if (settings.approachHeight < 5 || settings.approachHeight > 60) throw new ConfigException("gameplay/expedition.yml: ferry.approach_height must be 5 to 60.");
        if (settings.combatSeconds < 0) throw new ConfigException("gameplay/expedition.yml: conditions.combat_seconds cannot be negative.");
        if (settings.dropHeight < 20 || settings.dropHeight > 300) throw new ConfigException("gameplay/expedition.yml: drop.height_above_ground must be 20 to 300.");
        return settings;
    }
}
