package me.model.arsenalWorkshop.airsupport.data;

import org.bukkit.Material;
import org.bukkit.Particle;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.List;

/**
 * Immutable, validated view of airsupport.yml. A feature section that failed validation is {@code null}
 * (or has {@code enabled == false}) and the reason has already been logged by the parser.
 */
public record AirSupportSettings(
        boolean enabled,
        int tickIntervalTicks,
        int warningTicks,
        Messages messages,
        int promptTimeoutSeconds,
        int maxCoordinate,
        int maxActiveOperations,
        Map<String, Radio> radios,
        SupplyDrop supply,
        AutoDrop auto,
        Map<String, Strike> strikes,
        Restrictions restrictions,
        CooldownDisplay cooldownDisplay
) {

    public record Messages(String supplyWarning, String strikeWarning, String supplyLanded) {
    }

    /**
     * One radio item. {@code targetId} is the supply drop definition id (SUPPLY_DROP) or the strike id (AIR_STRIKE).
     */
    public record Radio(String id, AirSupportType type, boolean enabled, String itemId, int cooldownSeconds, String targetId, String displayName) {
    }

    public record Trail(Particle particle, int count, int intervalTicks) {
    }

    public record Parachute(double fallSpeed, Material material) {
    }

    public record SupplyDrop(int fallHeight, double fallSpeed, int chestCheckTicks, Trail trail, Parachute parachute) {
    }

    public record AutoDrop(
            boolean enabled,
            String worldName,
            int intervalTicks,
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int maxAttempts
    ) {
    }

    /** Submunitions released in mid-air by a CLUSTER strike. */
    public record Cluster(String explosiveId, int releaseHeight, int count, double spread) {
    }

    public record Strike(
            String id,
            StrikePattern pattern,
            String explosiveId,
            int spawnHeight,
            double initialSpeed,
            Material visualMaterial,
            Trail trail,
            int count,
            double spacing,
            double radius,
            int intervalTicks,
            Cluster cluster
    ) {
        /** Horizontal distance from the target that the strike can reach, used for restricted-zone checks. */
        public double footprintRadius() {
            return switch (pattern) {
                case SINGLE -> 0.0;
                case CARPET -> (count - 1) / 2.0 * spacing;
                case BARRAGE -> radius;
                case CLUSTER -> cluster == null ? 0.0 : cluster.spread() * 40.0;
            };
        }
    }

    public record Zone(String name, String world, int minX, int maxX, int minZ, int maxZ, Set<AirSupportType> types) {
    }

    public record Restrictions(Set<String> blockedWorlds, int spawnProtectionRadius, List<Zone> zones) {
        public static Restrictions none() {
            return new Restrictions(Set.of(), 0, List.of());
        }

        public boolean isWorldBlocked(String worldName) {
            return blockedWorlds.contains(worldName.toLowerCase(Locale.ROOT));
        }
    }

    public record CooldownDisplay(boolean enabled, String ready, String cooling) {
    }

    public Radio radio(String id) {
        return radios.get(id);
    }

    public boolean radioUsable(Radio radio) {
        if (!enabled || radio == null || !radio.enabled()) return false;

        return radio.type() == AirSupportType.SUPPLY_DROP ? supply != null : strikes.containsKey(radio.targetId());
    }

    public boolean autoEnabled() {
        return enabled && supply != null && auto != null && auto.enabled();
    }
}
