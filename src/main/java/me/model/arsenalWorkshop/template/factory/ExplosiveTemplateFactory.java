package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.explosive.data.*;
import me.model.arsenalWorkshop.explosive.effect.*;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ExplosiveTemplateFactory extends AbstractTemplateFactory<ExplosiveTemplate> {
    private static final int TICKS_PER_SECOND = 20;

    @Override
    public ExplosiveTemplate create(String id, ConfigurationSection section) {
        ExplosiveTemplate.Builder builder = applyCommonFields(ExplosiveTemplate.builder(), id, section);

        builder.fuseTicks(section.getInt("fuse_ticks", 0));
        builder.throwTemplate(parseThrow(section.getConfigurationSection("throw")));
        builder.physicsTemplate(parsePhysics(section.getConfigurationSection("physics")));
        builder.effects(parseEffects(section.getMapList("effects")));

        return builder.build();
    }

    private ExplosiveThrowTemplate parseThrow(ConfigurationSection section) {
        if (section == null) return new ExplosiveThrowTemplate(1.0, 0.0);
        return new ExplosiveThrowTemplate(section.getDouble("velocity", 1.0), section.getDouble("upward_velocity", 0.0));
    }

    private ExplosivePhysicsTemplate parsePhysics(ConfigurationSection section) {
        if (section == null) return new ExplosivePhysicsTemplate(true, true, 0.04, 0.4);

        return new ExplosivePhysicsTemplate(
                section.getBoolean("gravity", true),
                section.getBoolean("bounce", true),
                section.getDouble("gravity_strength", 0.04),
                section.getDouble("bounce_multiplier", 0.4)
        );
    }

    private List<ExplosiveEffectTemplate> parseEffects(List<Map<?, ?>> effectMaps) {
        List<ExplosiveEffectTemplate> effects = new ArrayList<>();

        for (Map<?, ?> map : effectMaps) {
            String typeValue = getRequiredString(map, "type");
            ExplosiveEffectType type = parseEffectType(typeValue);
            effects.add(parseEffect(type, map));
        }

        return effects;
    }

    private ExplosiveEffectTemplate parseEffect(ExplosiveEffectType type, Map<?, ?> map) {
        return switch (type) {
            case DAMAGE -> parseDamageEffect(map);
            case KNOCKBACK -> parseKnockbackEffect(map);
            case POTION -> parsePotionEffect(map);
            case FLASH -> parseFlashEffect(map);
            case FIRE -> parseFireEffect(map);
            case SMOKE -> parseSmokeEffect(map);
            case PARTICLE -> parseParticleEffect(map);
            case AUDIO -> parseAudioEffect(map);
            case TERRAIN -> parseTerrainEffect(map);
            case ZONE -> parseZoneEffect(map);
        };
    }

    private DamageEffectTemplate parseDamageEffect(Map<?, ?> map) {
        return new DamageEffectTemplate(
                getDouble(map, "damage", 0.0),
                getDouble(map, "radius", 1.0),
                getBoolean(map, "reduce_damage", false)
        );
    }

    private KnockbackEffectTemplate parseKnockbackEffect(Map<?, ?> map) {
        return new KnockbackEffectTemplate(
                getDouble(map, "radius", 1.0),
                getDouble(map, "strength", 0.0),
                getBoolean(map, "reduce_with_distance", false)
        );
    }

    private PotionEffectTemplate parsePotionEffect(Map<?, ?> map) {
        PotionEffectType effectType = parsePotionEffectType(getRequiredString(map, "effect"));
        int durationTicks = secondsToTicks(getDouble(map, "duration_seconds", 1.0));
        int level = getInt(map, "level", 1);
        int amplifier = Math.max(0, level - 1);
        double radius = getDouble(map, "radius", 1.0);

        return new PotionEffectTemplate(effectType, durationTicks, amplifier, radius);
    }

    private FlashEffectTemplate parseFlashEffect(Map<?, ?> map) {
        return new FlashEffectTemplate(
                getDouble(map, "radius", 1.0),
                secondsToTicks(getDouble(map, "duration_seconds", 1.0))
        );
    }

    private TerrainEffectTemplate parseTerrainEffect(Map<?, ?> map) {
        return new TerrainEffectTemplate(
                getDouble(map, "radius", 3.0),
                getDouble(map, "max_blast_resistance", 6.0),
                getDouble(map, "drop_chance", 0.2)
        );
    }

    private ZoneEffectTemplate parseZoneEffect(Map<?, ?> map) {
        List<ZoneEffectTemplate.ZonePotion> potions = new ArrayList<>();
        Object potionValue = map.get("potions");

        if (potionValue instanceof List<?> list) {
            for (Object element : list) {
                if (!(element instanceof Map<?, ?> potionMap)) throw new IllegalArgumentException("Zone 'potions' entries must be maps");

                potions.add(new ZoneEffectTemplate.ZonePotion(
                        parsePotionEffectType(getRequiredString(potionMap, "effect")),
                        secondsToTicks(getDouble(potionMap, "duration_seconds", 3.0)),
                        Math.max(0, getInt(potionMap, "level", 1) - 1)
                ));
            }
        } else if (potionValue != null) {
            throw new IllegalArgumentException("Zone 'potions' must be a list");
        }

        Object particleValue = map.get("particle");

        return new ZoneEffectTemplate(
                getDouble(map, "radius", 4.0),
                getDouble(map, "height", 3.0),
                secondsToTicks(getDouble(map, "duration_seconds", 10.0)),
                Math.max(1, secondsToTicks(getDouble(map, "pulse_seconds", 1.0))),
                potions,
                secondsToTicks(getDouble(map, "fire_seconds", 0.0)),
                getBoolean(map, "players_only", false),
                parseParticle(particleValue == null ? "SMOKE" : String.valueOf(particleValue)),
                parseColor(map.get("color")),
                getInt(map, "particle_count", 8)
        );
    }

    private FireEffectTemplate parseFireEffect(Map<?, ?> map) {
        return new FireEffectTemplate(
                getDouble(map, "radius", 1.0)
        );
    }

    private SmokeEffectTemplate parseSmokeEffect(Map<?, ?> map) {
        return new SmokeEffectTemplate(
                getDouble(map, "radius", 1.0),
                secondsToTicks(getDouble(map, "duration_seconds", 5.0)),
                secondsToTicks(getDouble(map, "expand_seconds", 0.0)),
                getInt(map, "update_interval_ticks", 4),
                getInt(map, "particle_count", 20),
                parseParticle(getRequiredString(map, "particle")),
                parseSolidBlock(map.get("solid_block")),
                getInt(map, "max_cells", 1500),
                getDouble(map, "interior_skip", 0.2)
        );
    }

    private Material parseSolidBlock(Object value) {
        if (value == null) return null;
        Material material = Material.matchMaterial(String.valueOf(value));
        if (material == null) throw new IllegalArgumentException("Unknown solid_block material: " + value);
        return material;
    }

    private ParticleEffectTemplate parseParticleEffect(Map<?, ?> map) {
        Particle particle = parseParticle(getRequiredString(map, "particle"));
        Color color = parseColor(map.get("color"));

        return new ParticleEffectTemplate(
                particle,
                getInt(map, "count", 1),
                getDouble(map, "radius", 0.0),
                color
        );
    }

    private AudioEffectTemplate parseAudioEffect(Map<?, ?> map) {
        return new AudioEffectTemplate(
                getRequiredString(map, "sound"),
                (float) getDouble(map, "volume", 1.0),
                (float) getDouble(map, "pitch", 1.0)
        );
    }

    private ExplosiveEffectType parseEffectType(String value) {
        try {
            return ExplosiveEffectType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown ExplosiveEffectType: " + value, exception);
        }
    }

    private Particle parseParticle(String value) {
        try {
            return Particle.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown Particle: " + value, exception);
        }
    }

    private PotionEffectType parsePotionEffectType(String value) {
        PotionEffectType effectType = PotionEffectType.getByName(value.toUpperCase(Locale.ROOT));
        if (effectType == null) throw new IllegalArgumentException("Unknown PotionEffectType: " + value);
        return effectType;
    }

    private String getRequiredString(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value == null) throw new IllegalArgumentException("Missing required property: " + key);
        String result = String.valueOf(value);
        if (result.isBlank()) throw new IllegalArgumentException("Property '" + key + "' must not be blank");
        return result;
    }

    private double getDouble(Map<?, ?> map, String key, double defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number number) return number.doubleValue();

        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Property '" + key + "' must be a number: " + value, exception);
        }
    }

    private int getInt(Map<?, ?> map, String key, int defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number number) return number.intValue();

        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Property '" + key + "' must be an integer: " + value, exception);
        }
    }

    private boolean getBoolean(Map<?, ?> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Boolean bool) return bool;
        return Boolean.parseBoolean(String.valueOf(value));
    }

    private int secondsToTicks(double seconds) {
        if (seconds < 0.0) throw new IllegalArgumentException("Duration must be >= 0 seconds");
        return (int) Math.round(seconds * TICKS_PER_SECOND);
    }

    private Color parseColor(Object value) {
        if (value == null) return null;

        String name = String.valueOf(value).trim().toUpperCase(Locale.ROOT);

        try {
            return DyeColor.valueOf(name).getColor();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown color: " + value, exception);
        }
    }

    private void validateColorComponent(String name, int value) {
        if (value < 0 || value > 255) throw new IllegalArgumentException("Color component '" + name + "' must be between 0 and 255");
    }
}