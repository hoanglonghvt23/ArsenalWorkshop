package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import me.model.arsenalWorkshop.airsupport.data.LootEntry;
import me.model.arsenalWorkshop.airsupport.data.StrikePattern;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
    private static final int MAX_STRIKE_BOMBS = 40;
    private static final String LEGACY_STRIKE_ID = "precision_bomb";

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
            logger.severe("[AirSupport] Invalid airsupport/airsupport.yml, module disabled: " + exception.getMessage());
            return new Result(disabled(), List.of());
        }

        AirSupportSettings.Messages messages = new AirSupportSettings.Messages(
                config.getString("warning.messages.supply_drop", "&e[Supply Drop] &fSupply drop inbound at &a{x}, {y}, {z}&f in &c{seconds}s&f."),
                config.getString("warning.messages.air_strike", "&c[Air Strike] &f{name} inbound at &a{x}, {y}, {z}&f in &c{seconds}s&f. Take cover!"),
                config.getString("warning.messages.supply_landed", "&e[Supply Drop] &f{name} has landed at &a{x}, {y}, {z}&f!")
        );

        List<SupplyDropDefinition> definitions = parseDefinitions(config.getConfigurationSection("supply_drops.definitions"));
        AirSupportSettings.SupplyDrop supply = guard("supply_drops", () -> parseSupply(config.getConfigurationSection("supply_drops")));
        AirSupportSettings.AutoDrop auto = guard("supply_drops.auto", () -> parseAuto(config.getConfigurationSection("supply_drops.auto"), definitions));
        Map<String, AirSupportSettings.Strike> strikes = parseStrikes(config);
        Map<String, AirSupportSettings.Radio> radios = parseRadios(config.getConfigurationSection("radios"), definitions, strikes);

        AirSupportSettings.Restrictions restrictions = guard("restrictions", () -> parseRestrictions(config.getConfigurationSection("restrictions")));
        if (restrictions == null) restrictions = AirSupportSettings.Restrictions.none();

        AirSupportSettings.CooldownDisplay display = new AirSupportSettings.CooldownDisplay(
                config.getBoolean("cooldown_display.enabled", true),
                config.getString("cooldown_display.ready", "&6{name} &8- &aReady"),
                config.getString("cooldown_display.cooling", "&6{name} &8- &cCooldown &f{time}")
        );

        AirSupportSettings settings = new AirSupportSettings(
                enabled,
                tickInterval,
                (int) Math.round(warningSeconds * TICKS_PER_SECOND),
                messages,
                promptTimeout,
                maxCoordinate,
                maxActive,
                radios,
                supply,
                auto,
                strikes,
                restrictions,
                display
        );

        return new Result(settings, definitions);
    }

    private AirSupportSettings disabled() {
        return new AirSupportSettings(false, 2, 100, new AirSupportSettings.Messages("", "", ""), 30, 30_000_000, 1,
                Map.of(), null, null, Map.of(), AirSupportSettings.Restrictions.none(),
                new AirSupportSettings.CooldownDisplay(false, "", ""));
    }

    // ---------------------------------------------------------------- radios

    private Map<String, AirSupportSettings.Radio> parseRadios(ConfigurationSection section, List<SupplyDropDefinition> definitions, Map<String, AirSupportSettings.Strike> strikes) {
        Map<String, AirSupportSettings.Radio> radios = new LinkedHashMap<>();

        if (section == null) {
            logger.warning("[AirSupport] radios is missing; no radio is available.");
            return radios;
        }

        Map<String, String> usedItems = new LinkedHashMap<>();

        for (String id : section.getKeys(false)) {
            ConfigurationSection radioSection = section.getConfigurationSection(id);

            if (radioSection == null) {
                logger.severe("[AirSupport] radios." + id + " is not a section; skipped.");
                continue;
            }

            AirSupportSettings.Radio radio = guard("radios." + id, () -> parseRadio(id, radioSection));
            if (radio == null) continue;

            if (radio.enabled()) {
                String problem = radio.type() == AirSupportType.SUPPLY_DROP
                        ? (findManual(definitions, radio.targetId()) == null ? "definition '" + radio.targetId() + "' is not an enabled supply drop definition with manual: true" : null)
                        : (strikes.containsKey(radio.targetId()) ? null : "strike '" + radio.targetId() + "' is not defined in strikes");

                if (problem != null) {
                    logger.severe("[AirSupport] radios." + id + " disabled: " + problem + ".");
                    continue;
                }

                String previous = usedItems.putIfAbsent(radio.itemId(), id);

                if (previous != null) {
                    logger.severe("[AirSupport] radios." + id + " disabled: item " + radio.itemId() + " is already used by radios." + previous + ".");
                    continue;
                }
            }

            radios.put(id, radio);
        }

        return radios;
    }

    private AirSupportSettings.Radio parseRadio(String id, ConfigurationSection section) {
        AirSupportType type = parseRadioType(id, section.getString("type"));

        boolean enabled = section.getBoolean("enabled", true);
        String itemId = requireString(section, "item");
        int cooldown = section.getInt("cooldown_seconds", 300);

        require(itemId.contains(":"), "item must be a namespaced ID: " + itemId);
        require(!itemId.toLowerCase(Locale.ROOT).startsWith("minecraft:"), "item must be an ItemsAdder item, not a vanilla item: " + itemId);
        require(cooldown >= 0, "cooldown_seconds must be >= 0");

        String target;

        if (type == AirSupportType.SUPPLY_DROP) {
            target = requireString(section, "definition");
        } else {
            // Older files have a single Air Strike radio without a strike id: it fires the original precision bomb.
            target = section.getString("strike", LEGACY_STRIKE_ID);
        }

        String fallbackName = type == AirSupportType.SUPPLY_DROP ? "Supply Drop Radio" : "Air Strike Radio";

        return new AirSupportSettings.Radio(id, type, enabled, itemId, cooldown, target, section.getString("display_name", fallbackName));
    }

    private AirSupportType parseRadioType(String id, String value) {
        if (value == null) {
            if (id.equals("supply_drop")) return AirSupportType.SUPPLY_DROP;
            if (id.equals("air_strike")) return AirSupportType.AIR_STRIKE;

            throw new IllegalArgumentException("type is required (SUPPLY_DROP or AIR_STRIKE)");
        }

        try {
            return AirSupportType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("type must be SUPPLY_DROP or AIR_STRIKE: " + value);
        }
    }

    private SupplyDropDefinition findManual(List<SupplyDropDefinition> definitions, String id) {
        for (SupplyDropDefinition definition : definitions) {
            if (definition.id().equals(id) && definition.enabled() && definition.manual()) return definition;
        }

        return null;
    }

    // ---------------------------------------------------------------- supply drops

    private AirSupportSettings.SupplyDrop parseSupply(ConfigurationSection section) {
        if (section == null) throw new IllegalArgumentException("section is missing");

        int fallHeight = section.getInt("fall.height", 60);
        double fallSpeed = section.getDouble("fall.speed", 0.5);
        double checkSeconds = section.getDouble("chest.check_interval_seconds", 2.0);

        require(fallHeight >= 3 && fallHeight <= MAX_WORLD_HEIGHT, "fall.height must be between 3 and " + MAX_WORLD_HEIGHT);
        require(fallSpeed >= 0.05 && fallSpeed <= 5.0, "fall.speed must be between 0.05 and 5.0");
        require(checkSeconds >= 0.25, "chest.check_interval_seconds must be >= 0.25");

        double parachuteSpeed = section.getDouble("parachute.speed", 0.15);
        String canopyName = section.getString("parachute.material", "WHITE_WOOL");
        Material canopy = Material.matchMaterial(canopyName);

        require(parachuteSpeed >= 0.05 && parachuteSpeed <= 5.0, "parachute.speed must be between 0.05 and 5.0");
        require(canopy != null && canopy.isBlock() && !canopy.isAir(), "parachute.material is not a valid block material: " + canopyName);

        return new AirSupportSettings.SupplyDrop(
                fallHeight,
                fallSpeed,
                (int) Math.round(checkSeconds * TICKS_PER_SECOND),
                parseTrail(section.getConfigurationSection("trail")),
                new AirSupportSettings.Parachute(parachuteSpeed, canopy)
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

        SupplyDropDefinition.Smoke smoke = null;

        if (section.getBoolean("smoke.enabled", section.isConfigurationSection("smoke"))) {
            double seconds = section.getDouble("smoke.duration_seconds", 60.0);
            require(seconds > 0.0, "smoke.duration_seconds must be > 0");

            smoke = new SupplyDropDefinition.Smoke(parseColor(section.getString("smoke.color", "RED")), (int) Math.round(seconds * TICKS_PER_SECOND));
        }

        return new SupplyDropDefinition(
                id,
                section.getString("display_name", id),
                section.getBoolean("enabled", true),
                section.getBoolean("manual", true),
                section.getBoolean("auto", false),
                minRolls,
                maxRolls,
                entries,
                section.getBoolean("parachute", false),
                smoke,
                section.getBoolean("announce_landing", false)
        );
    }

    // ---------------------------------------------------------------- strikes

    private Map<String, AirSupportSettings.Strike> parseStrikes(FileConfiguration config) {
        Map<String, AirSupportSettings.Strike> strikes = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("strikes");

        if (section == null) {
            // Backwards compatibility: older airsupport.yml files only have the single precision_bomb section.
            ConfigurationSection legacy = config.getConfigurationSection("precision_bomb");

            if (legacy != null) {
                AirSupportSettings.Strike strike = guard("precision_bomb", () -> parseStrike(LEGACY_STRIKE_ID, legacy));
                if (strike != null) strikes.put(LEGACY_STRIKE_ID, strike);
            } else {
                logger.warning("[AirSupport] strikes is missing; no air strike is available.");
            }

            return strikes;
        }

        for (String id : section.getKeys(false)) {
            ConfigurationSection strikeSection = section.getConfigurationSection(id);

            if (strikeSection == null) {
                logger.severe("[AirSupport] strikes." + id + " is not a section; skipped.");
                continue;
            }

            AirSupportSettings.Strike strike = guard("strikes." + id, () -> parseStrike(id, strikeSection));
            if (strike != null) strikes.put(id, strike);
        }

        return strikes;
    }

    private AirSupportSettings.Strike parseStrike(String id, ConfigurationSection section) {
        String patternName = section.getString("pattern", "SINGLE");
        StrikePattern pattern;

        try {
            pattern = StrikePattern.valueOf(patternName.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("pattern must be one of " + List.of(StrikePattern.values()) + ": " + patternName);
        }

        String explosiveId = requireString(section, "explosive_id");
        int spawnHeight = section.getInt("spawn_height", 80);
        double speed = section.getDouble("initial_speed", 0.5);
        String materialName = section.getString("visual.material", "TNT");

        require(spawnHeight >= 3 && spawnHeight <= MAX_WORLD_HEIGHT, "spawn_height must be between 3 and " + MAX_WORLD_HEIGHT);
        require(speed > 0.0 && speed <= 5.0, "initial_speed must be > 0 and <= 5.0");

        Material material = Material.matchMaterial(materialName);
        require(material != null && material.isItem() && !material.isAir(), "visual.material is not a valid item material: " + materialName);

        AirSupportSettings.Trail trail = parseTrail(section.getConfigurationSection("trail"));

        int count = 1;
        double spacing = 0.0;
        double radius = 0.0;
        int interval = 0;
        AirSupportSettings.Cluster cluster = null;

        switch (pattern) {
            case CARPET -> {
                count = section.getInt("count", 8);
                spacing = section.getDouble("spacing", 4.0);
                interval = section.getInt("interval_ticks", 4);

                require(count >= 2 && count <= MAX_STRIKE_BOMBS, "count must be between 2 and " + MAX_STRIKE_BOMBS);
                require(spacing >= 1.0 && spacing <= 32.0, "spacing must be between 1 and 32");
                require(interval >= 0 && interval <= 100, "interval_ticks must be between 0 and 100");
            }
            case BARRAGE -> {
                count = section.getInt("count", 12);
                radius = section.getDouble("radius", 15.0);
                double durationSeconds = section.getDouble("duration_seconds", 8.0);

                require(count >= 2 && count <= MAX_STRIKE_BOMBS, "count must be between 2 and " + MAX_STRIKE_BOMBS);
                require(radius >= 2.0 && radius <= 64.0, "radius must be between 2 and 64");
                require(durationSeconds >= 0.0 && durationSeconds <= 120.0, "duration_seconds must be between 0 and 120");

                interval = (int) Math.round(durationSeconds * TICKS_PER_SECOND / count);
            }
            case CLUSTER -> {
                ConfigurationSection clusterSection = section.getConfigurationSection("cluster");
                require(clusterSection != null, "cluster section is required for pattern CLUSTER");

                String clusterExplosive = requireString(clusterSection, "explosive_id");
                int releaseHeight = clusterSection.getInt("release_height", 25);
                int clusterCount = clusterSection.getInt("count", 8);
                double spread = clusterSection.getDouble("spread", 0.35);

                require(releaseHeight >= 3 && releaseHeight < spawnHeight, "cluster.release_height must be >= 3 and lower than spawn_height");
                require(clusterCount >= 2 && clusterCount <= MAX_STRIKE_BOMBS, "cluster.count must be between 2 and " + MAX_STRIKE_BOMBS);
                require(spread > 0.0 && spread <= 2.0, "cluster.spread must be > 0 and <= 2.0");

                cluster = new AirSupportSettings.Cluster(clusterExplosive, releaseHeight, clusterCount, spread);
            }
            case SINGLE -> {
            }
        }

        return new AirSupportSettings.Strike(id, pattern, explosiveId, spawnHeight, speed, material, trail, count, spacing, radius, interval, cluster);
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

    // ---------------------------------------------------------------- restrictions

    private AirSupportSettings.Restrictions parseRestrictions(ConfigurationSection section) {
        if (section == null) return AirSupportSettings.Restrictions.none();

        Set<String> blockedWorlds = new HashSet<>();
        for (String world : section.getStringList("blocked_worlds")) blockedWorlds.add(world.toLowerCase(Locale.ROOT));

        int spawnRadius = section.getInt("spawn_protection_radius", 0);
        require(spawnRadius >= 0, "spawn_protection_radius must be >= 0");

        List<AirSupportSettings.Zone> zones = new ArrayList<>();
        ConfigurationSection zoneSection = section.getConfigurationSection("zones");

        if (zoneSection != null) {
            for (String name : zoneSection.getKeys(false)) {
                ConfigurationSection zone = zoneSection.getConfigurationSection(name);

                if (zone == null) {
                    logger.severe("[AirSupport] restrictions.zones." + name + " is not a section; skipped.");
                    continue;
                }

                AirSupportSettings.Zone parsed = guard("restrictions.zones." + name, () -> parseZone(name, zone));
                if (parsed != null) zones.add(parsed);
            }
        }

        return new AirSupportSettings.Restrictions(Set.copyOf(blockedWorlds), spawnRadius, List.copyOf(zones));
    }

    private AirSupportSettings.Zone parseZone(String name, ConfigurationSection section) {
        String world = requireString(section, "world");
        int minX = section.getInt("min_x");
        int maxX = section.getInt("max_x");
        int minZ = section.getInt("min_z");
        int maxZ = section.getInt("max_z");

        require(minX <= maxX && minZ <= maxZ, "min_x/min_z must not be greater than max_x/max_z");

        Set<AirSupportType> types = EnumSet.noneOf(AirSupportType.class);
        List<String> blocked = section.isList("block") ? section.getStringList("block") : List.of("air_strike");

        for (String value : blocked) {
            try {
                types.add(AirSupportType.valueOf(value.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("block entries must be air_strike or supply_drop: " + value);
            }
        }

        require(!types.isEmpty(), "block must list at least one of air_strike, supply_drop");

        return new AirSupportSettings.Zone(name, world, minX, maxX, minZ, maxZ, Set.copyOf(types));
    }

    // ---------------------------------------------------------------- helpers

    private Color parseColor(String value) {
        String text = value.trim();

        if (text.startsWith("#") && text.length() == 7) {
            try {
                return Color.fromRGB(Integer.parseInt(text.substring(1), 16));
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("smoke.color is not a valid #RRGGBB value: " + value);
            }
        }

        try {
            return DyeColor.valueOf(text.toUpperCase(Locale.ROOT)).getColor();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("smoke.color must be a dye color name or #RRGGBB: " + value);
        }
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
