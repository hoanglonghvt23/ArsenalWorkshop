package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Stateless check of a target against the configured restrictions (blocked worlds, spawn protection, zones).
 * The reach of the strike is included, so a bomb line that would cross into a zone is rejected as well.
 */
public final class RestrictionChecker {

    /** @return the reason the target is forbidden, or null when it is allowed. */
    public String check(AirSupportSettings.Restrictions restrictions, AirSupportType type, World world, int x, int z, double footprintRadius) {
        if (restrictions.isWorldBlocked(world.getName())) return "Air support is not allowed in this world.";

        int reach = (int) Math.ceil(footprintRadius);

        if (type == AirSupportType.AIR_STRIKE && restrictions.spawnProtectionRadius() > 0) {
            Location spawn = world.getSpawnLocation();
            double dx = x + 0.5 - spawn.getX();
            double dz = z + 0.5 - spawn.getZ();
            double limit = restrictions.spawnProtectionRadius() + reach;

            if (dx * dx + dz * dz <= limit * limit) return "Air strikes are not allowed near the world spawn.";
        }

        for (AirSupportSettings.Zone zone : restrictions.zones()) {
            if (!zone.types().contains(type)) continue;
            if (!zone.world().equalsIgnoreCase(world.getName())) continue;

            if (x >= zone.minX() - reach && x <= zone.maxX() + reach && z >= zone.minZ() - reach && z <= zone.maxZ() + reach) {
                return "The target is inside or too close to the protected zone '" + zone.name() + "'.";
            }
        }

        return null;
    }
}
