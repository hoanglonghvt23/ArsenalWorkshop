package me.model.arsenalWorkshop.drone;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** One drone of vehicle/drone.yml. {@code speed} is in blocks per tick (the file uses blocks per second). */
public record DroneSettings(String id, String displayName, String model, Vector3f offset, float scale, float yawOffset,
                            float viewRange, float pilotViewBehind, double speed, double range, double maxHeight,
                            int batterySeconds, int rechargeSeconds, double health, int zoomLevel,
                            String warhead, int armTicks) {

    /** Drones in file order. One whose model item does not exist is left out with a warning. */
    public static Map<String, DroneSettings> load(FileConfiguration config, ItemResolver itemResolver, ExplosiveRegistry explosives, Logger logger) {
        Map<String, DroneSettings> drones = new LinkedHashMap<>();
        for (String id : config.getKeys(false)) {
            ConfigurationSection section = config.getConfigurationSection(id);
            if (section == null) throw error(id, "must be a section");

            String model = section.getString("model.item");
            if (model == null) throw error(id, "model.item is required");
            if (!itemResolver.exists(model)) {
                logger.warning("Drone '" + id + "' skipped: unknown item '" + model + "'.");
                continue;
            }

            String warhead = null;
            if (section.isConfigurationSection("warhead")) {
                warhead = section.getString("warhead.explosive");
                if (warhead == null) throw error(id, "warhead.explosive is required");
                if (!explosives.contains(warhead)) {
                    logger.warning("Drone '" + id + "' skipped: unknown explosive '" + warhead + "'.");
                    continue;
                }
            }

            drones.put(id, new DroneSettings(id,
                    section.getString("display_name", id),
                    model,
                    offset(section, id),
                    (float) number(section, id, "model.scale", 1.0, 0.1, 10.0),
                    (float) number(section, id, "model.yaw_offset", 0.0, -360.0, 360.0),
                    (float) number(section, id, "model.view_range", 1.0, 0.1, 10.0),
                    (float) number(section, id, "model.pilot_view_behind", 0.9, 0.0, 5.0),
                    number(section, id, "movement.max_speed", 9.0, 1.0, 30.0) / 20.0,
                    number(section, id, "link.range", 100.0, 10.0, 1000.0),
                    number(section, id, "link.max_height", 40.0, 3.0, 320.0),
                    (int) number(section, id, "battery.duration_seconds", 90, 5, 3600),
                    (int) number(section, id, "battery.recharge_seconds", 60, 0, 3600),
                    number(section, id, "durability.health", 12.0, 1.0, 1000.0),
                    (int) number(section, id, "camera.zoom_level", 4, 2, 6),
                    warhead,
                    (int) Math.round(number(section, id, "warhead.arm_seconds", 1.5, 0.0, 30.0) * 20)));
        }
        return drones;
    }

    private static double number(ConfigurationSection section, String id, String path, double fallback, double min, double max) {
        Object raw = section.get(path, fallback);
        if (!(raw instanceof Number value) || value.doubleValue() < min || value.doubleValue() > max) {
            throw error(id, path + " must be a number from " + min + " to " + max);
        }
        return value.doubleValue();
    }

    private static Vector3f offset(ConfigurationSection section, String id) {
        if (!section.contains("model.offset")) return new Vector3f();
        List<Double> values = section.getDoubleList("model.offset");
        if (values.size() != 3) throw error(id, "model.offset must be [x, y, z]");
        return new Vector3f(values.get(0).floatValue(), values.get(1).floatValue(), values.get(2).floatValue());
    }

    private static ConfigException error(String id, String message) {
        return new ConfigException("vehicle/drone.yml, drone '" + id + "': " + message);
    }
}
