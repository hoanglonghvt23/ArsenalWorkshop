package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.LootEntry;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Parses and validates airsupport.yml. Invalid values are never replaced silently: the affected feature
 * is disabled and the reason is logged with the offending config path.
 */
public final class AirSupportSettingsParser {
    private static final int TICKS_PER_SECOND = 20;
    private static final int CHEST_SLOTS = 27;
    private static final int MAX_WORLD_HEIGHT = 640;

    public record Result(AirSupportSettings settings, List<SupplyDropDefinition> definitions) {
    }

    private final Logger logger;

    public AirSupportSettingsParser(Logger logger) {
        this.logger = logger;
    }

    public Result parse(FileConfiguration config) {
        boolean enabled = config.getBoolean("enabled", true);

        int tickInterval = config.getInt("tick_interval_ticks", 2);
        double warningSeconds = config.getDouble("warning.seconds", 5.0);
        int promptTimeout = config.getInt("input.timeout_seconds", 30);
        int maxCoordinate = config.getInt("input.max_coordinate", 30_000_000);
        int maxActive = config.getInt("limits.max_active_operations", 20);

        try {
            require(tickInterval >= 1 && tickInterval <= 20, "tick_interval_ticks must be between 1 and 20");
            require(warningSeconds >= 0.0, "warning.seconds must be >= 0");
            require(promptTimeout >= 5 && promptTimeout <= 600, "input.timeout_seconds must be between 5 and 600");
            require(maxCoordinate >= 1 && maxCoordinate <= 30_000_000, "input.max_coordinate must be between 1 and 30000000");
            require(maxActive >= 1, "limits.max_active_operations must be >= 1");
        } catch (IllegalArgumentException exception) {
            logger.severe("[AirSupport] Invalid airsupport.yml, module disabled: " + exception.getMessage());
            return new Result(disabled(), List.of());
        }

        AirSupportSettings.Messages messages = new AirSupportSettings.Messages(
                config.getString("warning.messages.supply_drop", "&e[Supply Drop] &fSupply drop inbound at &a{x}, {y}, {z}&f in &c{seconds}s&f."),
                config.getString("warning.messages.air_strike", "&c[Air Strike] &fPrecision bomb inbound at &a{x}, {y}, {z}&f in &c{seconds}s&f. Take cover!")
        );

        List<SupplyDropDefinition> definitions = parseDefinitions(config.getConfigurationSection("supply_drops.definitions"));
        AirSupportSettings.SupplyDrop supply = guard("supply_drops", () -> parseSupply(config.getConfigurationSection("supply_drops")));
        AirSupportSettings.AutoDrop auto = guard("supply_drops.auto", () -> parseAuto(config.getConfigurationSection("supply_drops.auto"), definitions));
        AirSupportSettings.PrecisionBomb bomb = guard("precision_bomb", () -> parseBomb(config.getConfigurationSection("precision_bomb")));

        AirSupportSettings.Radio supplyRadio = guard("radios.supply_drop", () -> parseRadio(config.getConfigurationSection("radios.supply_drop"), true));
        AirSupportSettings.Radio strikeRadio = guard("radios.air_strike", () -> parseRadio(config.getConfigurationSection("radios.air_strike"), false));

        if (supply != null && supplyRadio != null && supplyRadio.enabled() && findManual(definitions, supplyRadio.definitionId()) == null) {
            logger.severe("[AirSupport] radios.supply_drop.definition '" + supplyRadio.definitionId()
                    + "' is not an enabled definition with manual: true. Supply Drop Radio disabled.");
            supplyRadio = null;
        }

        if (supplyRadio != null && strikeRadio != null && supplyRadio.itemId().equals(strikeRadio.itemId())) {
            logger.severe("[AirSupport] radios.supply_drop.item and radios.air_strike.item must be different. Both radios disabled.");
            supplyRadio = null;
            strikeRadio = null;
        }

        AirSupportSettings settings = new AirSupportSettings(
                enabled,
                tickInterval,
                (int) Math.round(warningSeconds * TICKS_PER_SECOND),
                messages,
                promptTimeout,
                maxCoordinate,
                maxActive,
                supplyRadio,
                strikeRadio,
                supply,
                auto,
                bomb
        );

        return new Result(settings, definitions);
    }

    private AirSupportSettings disabled() {
        return new AirSupportSettings(false, 2, 100, new AirSupportSettings.Messages("", ""), 30, 30_000_000, 1, null, null, null, null, null);
    }

    private SupplyDropDefinition findManual(List<SupplyDropDefinition> definitions, String id) {
        for (SupplyDropDefinition definition : definitions) {
            if (definition.id().equals(id) && definition.enabled() && definition.manual()) return definition;
        }

        return null;
    }

    private AirSupportSettings.Radio parseRadio(ConfigurationSection section, boolean supply) {
        if (section == null) throw new IllegalArgumentException("section is missing");

        boolean enabled = section.getBoolean("enabled", true);
        String itemId = requireString(section, "item");
        int cooldown = section.getInt("cooldown_seconds", 300);

        require(itemId.contains(":"), "item must be a namespaced ID: " + itemId);
        require(!itemId.toLowerCase(Locale.ROOT).startsWith("minecraft:"), "item must be an ItemsAdder item, not a vanilla item: " + itemId);
        require(cooldown >= 0, "cooldown_seconds must be >= 0");

        String definition = supply ? requireString(section, "definition") : null;

        return new AirSupportSettings.Radio(enabled, itemId, cooldown, definition);
    }

    private AirSupportSettings.SupplyDrop parseSupply(ConfigurationSection section) {
        if (section == null) throw new IllegalArgumentException("section is missing");

        int fallHeight = section.getInt("fall.height", 60);
        double fallSpeed = section.getDouble("fall.speed", 0.5);
        double checkSeconds = section.getDouble("chest.check_interval_seconds", 2.0);

        require(fallHeight >= 3 && fallHeight <= MAX_WORLD_HEIGHT, "fall.height must be between 3 and " + MAX_WORLD_HEIGHT);
        require(fallSpeed >= 0.05 && fallSpeed <= 5.0, "fall.speed must be between 0.05 and 5.0");
        require(checkSeconds >= 0.25, "chest.check_interval_seconds must be >= 0.25");

        return new AirSupportSettings.SupplyDrop(
                fallHeight,
                fallSpeed,
                (int) Math.round(checkSeconds * TICKS_PER_SECOND),
                parseTrail(section.getConfigurationSection("trail"))
        );
    }

    private AirSupportSettings.AutoDrop parseAuto(ConfigurationSection section, List<SupplyDropDefinition> definitions) {
        if (section == null) throw new IllegalArgumentException("section is missing");

        boolean enabled = section.getBoolean("enabled", false);
        if (!enabled) return new AirSupportSettings.AutoDrop(false, "", 0, 0, 0, 0, 0, 0);

        String world = requireString(section, "world");
        double intervalSeconds = section.getDouble("interval_seconds", 1800.0);
        int minX = section.getInt("area.min_x");
        int maxX = section.getInt("area.max_x");
        int minZ = section.getInt("area.min_z");
        int maxZ = section.getInt("area.max_z");
        int attempts = section.getInt("max_attempts", 10);

        require(intervalSeconds >= 10.0, "interval_seconds must be >= 10");
        require(minX < maxX && minZ < maxZ, "area.min_x/min_z must be lower than area.max_x/max_z");
        require(attempts >= 1 && attempts <= 100, "max_attempts must be between 1 and 100");
        require(definitions.stream().anyMatch(definition -> definition.enabled() && definition.auto()),
                "no enabled supply drop definition has auto: true");

        return new AirSupportSettings.AutoDrop(true, world, (int) Math.round(intervalSeconds * TICKS_PER_SECOND), minX, maxX, minZ, maxZ, attempts);
    }

    private AirSupportSettings.PrecisionBomb parseBomb(ConfigurationSection section) {
        if (section == null) throw new IllegalArgumentException("section is missing");

        String explosiveId = requireString(section, "explosive_id");
        int spawnHeight = section.getInt("spawn_height", 80);
        double speed = section.getDouble("initial_speed", 0.5);
        String materialName = section.getString("visual.material", "TNT");

        require(spawnHeight >= 3 && spawnHeight <= MAX_WORLD_HEIGHT, "spawn_height must be between 3 and " + MAX_WORLD_HEIGHT);
        require(speed > 0.0 && speed <= 5.0, "initial_speed must be > 0 and <= 5.0");

        Material material = Material.matchMaterial(materialName);
        require(material != null && material.isItem() && !material.isAir(), "visual.material is not a valid item material: " + materialName);

        return new AirSupportSettings.PrecisionBomb(explosiveId, spawnHeight, speed, material, parseTrail(section.getConfigurationSection("trail")));
    }

    private AirSupportSettings.Trail parseTrail(ConfigurationSection section) {
        if (section == null) return new AirSupportSettings.Trail(Particle.CLOUD, 0, 1);

        String name = section.getString("particle", "CLOUD");
        int count = section.getInt("count", 3);
        int interval = section.getInt("interval_ticks", 2);

        Particle particle;

        try {
            particle = Particle.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("trail.particle is unknown: " + name);
        }

        require(particle.getDataType() == Void.class, "trail.particle requires extra data and is not supported: " + name);
        require(count >= 0 && count <= 50, "trail.count must be between 0 and 50");
        require(interval >= 1, "trail.interval_ticks must be >= 1");

        return new AirSupportSettings.Trail(particle, count, interval);
    }

    private List<SupplyDropDefinition> parseDefinitions(ConfigurationSection section) {
        List<SupplyDropDefinition> definitions = new ArrayList<>();

        if (section == null) {
            logger.warning("[AirSupport] supply_drops.definitions is missing; no supply drop is available.");
            return definitions;
        }

        for (String id : section.getKeys(false)) {
            ConfigurationSection definition = section.getConfigurationSection(id);

            if (definition == null) {
                logger.severe("[AirSupport] supply_drops.definitions." + id + " is not a section; skipped.");
                continue;
            }

            try {
                definitions.add(parseDefinition(id, definition));
            } catch (IllegalArgumentException exception) {
                logger.severe("[AirSupport] supply_drops.definitions." + id + " skipped: " + exception.getMessage());
            }
        }

        return definitions;
    }

    private SupplyDropDefinition parseDefinition(String id, ConfigurationSection section) {
        int minRolls = section.getInt("rolls.min", 3);
        int maxRolls = section.getInt("rolls.max", minRolls);

        require(minRolls >= 1 && maxRolls <= CHEST_SLOTS, "rolls must be between 1 and " + CHEST_SLOTS);

        List<LootEntry> entries = new ArrayList<>();
        int index = 0;

        for (Map<?, ?> map : section.getMapList("entries")) {
            Object item = map.get("item");
            require(item != null, "entries[" + index + "].item is missing");

            int min = toInt(map.get("min"), 1, "entries[" + index + "].min");
            int max = toInt(map.get("max"), min, "entries[" + index + "].max");

            try {
                entries.add(new LootEntry(String.valueOf(item), min, max));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("entries[" + index + "]: " + exception.getMessage());
            }

            index++;
        }

        return new SupplyDropDefinition(
                id,
                section.getBoolean("enabled", true),
                section.getBoolean("manual", true),
                section.getBoolean("auto", false),
                minRolls,
                maxRolls,
                entries
        );
    }

    private int toInt(Object value, int fallback, String path) {
        if (value == null) return fallback;
        if (value instanceof Number number) return number.intValue();

        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(path + " must be an integer: " + value);
        }
    }

    private String requireString(ConfigurationSection section, String key) {
        String value = section.getString(key);
        require(value != null && !value.isBlank(), key + " is required");
        return value;
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private <T> T guard(String path, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (IllegalArgumentException exception) {
            logger.severe("[AirSupport] " + path + " is invalid, feature disabled: " + exception.getMessage());
            return null;
        }
    }
}
