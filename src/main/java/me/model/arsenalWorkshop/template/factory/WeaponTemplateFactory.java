package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.template.AbstractTemplateFactory;
import me.model.arsenalWorkshop.weapon.type.FireMode;
import me.model.arsenalWorkshop.weapon.type.ReloadType;
import me.model.arsenalWorkshop.weapon.type.WeaponType;
import me.model.arsenalWorkshop.weapon.template.*;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class WeaponTemplateFactory extends AbstractTemplateFactory<WeaponTemplate> {
    @Override
    public WeaponTemplate create(String id, ConfigurationSection section) {
        WeaponTemplate.Builder builder = applyCommonFields(WeaponTemplate.builder(), id, section);

        WeaponType type = parseWeaponType(Objects.requireNonNull(section.getString("gun_type", "RIFLE")));
        builder.weaponType(type);
        builder.fireModes(parseFireModes(id, section));
        builder.projectiles(section.getInt("projectiles", 1));
        builder.burstShots(section.getInt("burst_shots", 3));
        builder.fireRateRpm(section.getInt("fire_rate_rpm", 600));
        builder.spread(section.getDouble("spread", 0.0));
        builder.range(section.getDouble("range"));
        builder.damage(parseDamage(section.getConfigurationSection("damage")));
        builder.magazineIds(section.getStringList("magazine"));
        builder.reload(parseReload(section.getConfigurationSection("reload")));
        builder.recoil(parseRecoil(section.getConfigurationSection("recoil")));
        builder.penetration(parsePenetration(section.getConfigurationSection("penetration")));
        builder.jamChance(section.getDouble("jam.chance", 0.0));
        builder.shotsPerDurability(section.getInt("shots_per_point", 5));
        builder.equipTimeMillis(Math.round(section.getDouble("equip_time", defaultEquipSeconds(type)) * 1000.0));
        builder.audio(parseAudio(section.getConfigurationSection("audio")));
        builder.scope(parseScope(section.getConfigurationSection("scope")));
        builder.rocket(parseRocket(id, section.getConfigurationSection("rocket")));
        builder.flamethrower(parseFlamethrower(id, section.getConfigurationSection("flame")));

        return builder.build();
    }

    /** Draw time in seconds when the weapon has no {@code equip_time}: heavier weapon classes take longer. */
    private static double defaultEquipSeconds(WeaponType type) {
        return switch (type) {
            case PISTOL -> 0.3;
            case SMG -> 0.45;
            case RIFLE -> 0.6;
            case SHOTGUN -> 0.7;
            case FLAMETHROWER -> 0.8;
            case SNIPER -> 0.9;
            case MACHINEGUN, LAUNCHER -> 1.0;
        };
    }

    private WeaponType parseWeaponType(String value) {
        try {
            return WeaponType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown WeaponType: " + value, exception);
        }
    }

    /** `fire_modes: [AUTO, SEMI_AUTO]` (1 or 2 entries, first is the default) or the single `fire_mode: AUTO`. */
    private List<FireMode> parseFireModes(String id, ConfigurationSection section) {
        List<String> raw = section.isList("fire_modes")
                ? section.getStringList("fire_modes")
                : List.of(Objects.requireNonNull(section.getString("fire_mode", "SINGLE")));

        if (raw.isEmpty() || raw.size() > 2) {
            throw new IllegalArgumentException("Weapon '" + id + "' must declare 1 or 2 fire modes, found " + raw.size() + ".");
        }

        List<FireMode> modes = raw.stream().map(this::parseFireMode).distinct().toList();
        if (modes.size() != raw.size()) {
            throw new IllegalArgumentException("Weapon '" + id + "' declares the same fire mode twice.");
        }
        return modes;
    }

    private FireMode parseFireMode(String value) {
        try {
            return FireMode.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown FireMode: " + value, exception);
        }
    }

    private DamageTemplate parseDamage(ConfigurationSection section) {
        if (section == null) {
            return DamageTemplate.builder().build();
        }

        return DamageTemplate.builder()
                .head(section.getDouble("head", 0.0))
                .body(section.getDouble("body", 0.0))
                .feet(section.getDouble("feet", 0.0))
                .build();
    }

    private RecoilTemplate parseRecoil(ConfigurationSection section) {
        if (section == null) {
            return RecoilTemplate.builder().build();
        }

        return RecoilTemplate.builder()
                .horizontal(section.getDouble("horizontal", 0.0))
                .vertical(section.getDouble("vertical", 0.0))
                .build();
    }

    private PenetrationTemplate parsePenetration(ConfigurationSection section) {
        if (section == null) {
            return PenetrationTemplate.builder().build();
        }

        return PenetrationTemplate.builder()
                .wall(section.getInt("wall_blocks", 0))
                .armor(section.getDouble("armor", 0.0))
                .blocks(parseMaterials(section.getStringList("blocks")))
                .build();
    }

    private List<Material> parseMaterials(List<String> values) {
        return values.stream().map(value -> {
                    try {
                        return Material.valueOf(value.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("Unknown Material: " + value, exception);
                    }
                }).toList();
    }

    private ReloadTemplate parseReload(ConfigurationSection section) {
        if (section == null) {
            return ReloadTemplate.builder().build();
        }

        return ReloadTemplate.builder()
                .duration(section.getDouble("duration", 0.0))
                .type(parseReloadType(section.getString("type", "MAGAZINE")))
                .internalCapacity(section.getInt("internal_capacity", 0))
                .build();
    }

    private ReloadType parseReloadType(String value) {
        try {
            return ReloadType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown ReloadType: " + value, exception);
        }
    }

    private AudioTemplate parseAudio(ConfigurationSection section) {
        if (section == null) return AudioTemplate.builder().build();

        return AudioTemplate.builder()
                .fire(section.getString("fire"))
                .reload(section.getString("reload"))
                .dryFire(section.getString("dry_fire"))
                .jam(section.getString("jam"))
                .unjam(section.getString("unjam"))
                .volume((float) section.getDouble("volume", 1.0))
                .pitch((float) section.getDouble("pitch", 1.0))
                .build();
    }

    private ScopeTemplate parseScope(ConfigurationSection section) {
        if (section == null) return ScopeTemplate.builder().enabled(false).build();

        return ScopeTemplate.builder()
                .enabled(section.getBoolean("enabled", false))
                .zoomLevel(section.getInt("zoom_level", 1))
                .recoilMultiplier(section.getDouble("recoil_multiplier", 0.5))
                .overlay(section.getString("overlay"))
                .cameraOverlay(section.getString("camera_overlay"))
                .build();
    }

    private RocketTemplate parseRocket(String weaponId, ConfigurationSection section) {
        if (section == null) return null;

        try {
            return new RocketTemplate(
                    section.getString("explosive", ""),
                    section.getDouble("speed", 1.5),
                    section.getInt("max_lifetime_ticks", 100),
                    section.getDouble("gravity", 0.0),
                    section.contains("trail_particle") ? parseParticle(section.getString("trail_particle")) : null,
                    section.getInt("trail_count", 2),
                    parseHoming(section.getConfigurationSection("homing"))
            );
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid rocket settings for weapon '" + weaponId + "': " + exception.getMessage(), exception);
        }
    }

    private RocketTemplate.Homing parseHoming(ConfigurationSection section) {
        if (section == null) return null;
        return new RocketTemplate.Homing(
                section.getDouble("lock_seconds", 3.0),
                section.getDouble("lock_range", 120.0),
                section.getDouble("cone_degrees", 8.0),
                section.getDouble("turn_degrees", 6.0));
    }

    private FlamethrowerTemplate parseFlamethrower(String weaponId, ConfigurationSection section) {
        if (section == null) return null;

        try {
            return new FlamethrowerTemplate(
                    section.getDouble("speed", 0.9),
                    section.getDouble("hit_radius", 0.5),
                    section.getInt("hit_interval_ticks", 10),
                    section.getInt("burn_ticks", 80),
                    parseParticle(section.getString("particle", "FLAME")),
                    section.getInt("particle_count", 2),
                    section.getBoolean("ignite_blocks", false)
            );
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid flame settings for weapon '" + weaponId + "': " + exception.getMessage(), exception);
        }
    }

    private Particle parseParticle(String value) {
        try {
            return Particle.valueOf(Objects.requireNonNull(value, "particle").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new IllegalArgumentException("Unknown Particle: " + value, exception);
        }
    }
}
