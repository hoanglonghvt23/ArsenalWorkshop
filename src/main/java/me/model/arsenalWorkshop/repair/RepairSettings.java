package me.model.arsenalWorkshop.repair;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * @param kitItem     item id of the repair kit (ItemsAdder id or {@code minecraft:} id)
 * @param vehicleKitItem item id of the kit that repairs vehicles
 * @param uses        repairs one fresh kit can do
 * @param fullSeconds time to repair a weapon from 0% to 100% durability
 * @param minSeconds  shortest repair time, however little is missing
 */
public record RepairSettings(String kitItem, String vehicleKitItem, int uses, double fullSeconds, double minSeconds) {

    public static RepairSettings load(FileConfiguration configuration) {
        String kitItem = configuration.getString("kit.item", "arsenal:repair_kit");
        String vehicleKitItem = configuration.getString("kit.vehicle_item", "arsenal:vehicle_repair_kit");
        int uses = configuration.getInt("kit.uses", 8);
        double fullSeconds = configuration.getDouble("repair.full_seconds", 12.0);
        double minSeconds = configuration.getDouble("repair.min_seconds", 2.0);

        if (kitItem == null || !kitItem.contains(":")) throw new ConfigException("gameplay/repair.yml: kit.item must be a namespaced item id.");
        if (vehicleKitItem == null || !vehicleKitItem.contains(":")) throw new ConfigException("gameplay/repair.yml: kit.vehicle_item must be a namespaced item id.");
        if (uses < 1) throw new ConfigException("gameplay/repair.yml: kit.uses must be at least 1.");
        if (fullSeconds <= 0 || minSeconds < 0) throw new ConfigException("gameplay/repair.yml: repair times must be positive.");

        return new RepairSettings(kitItem, vehicleKitItem, uses, fullSeconds, Math.min(minSeconds, fullSeconds));
    }
}
