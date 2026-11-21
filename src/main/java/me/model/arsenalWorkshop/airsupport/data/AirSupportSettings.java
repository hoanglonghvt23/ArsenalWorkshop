package me.model.arsenalWorkshop.airsupport.data;

import org.bukkit.Material;
import org.bukkit.Particle;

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
        Radio supplyRadio,
        Radio strikeRadio,
        SupplyDrop supply,
        AutoDrop auto,
        PrecisionBomb bomb
) {

    public record Messages(String supplyWarning, String strikeWarning) {
    }

    public record Radio(boolean enabled, String itemId, int cooldownSeconds, String definitionId) {
    }

    public record Trail(Particle particle, int count, int intervalTicks) {
    }

    public record SupplyDrop(int fallHeight, double fallSpeed, int chestCheckTicks, Trail trail) {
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

    public record PrecisionBomb(String explosiveId, int spawnHeight, double initialSpeed, Material visualMaterial, Trail trail) {
    }

    public boolean supplyRadioEnabled() {
        return enabled && supply != null && supplyRadio != null && supplyRadio.enabled();
    }

    public boolean strikeRadioEnabled() {
        return enabled && bomb != null && strikeRadio != null && strikeRadio.enabled();
    }

    public boolean autoEnabled() {
        return enabled && supply != null && auto != null && auto.enabled();
    }
}
