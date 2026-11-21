package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.weapon.data.PenetrationResult;
import me.model.arsenalWorkshop.weapon.data.ShotResult;
import me.model.arsenalWorkshop.weapon.template.PenetrationTemplate;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class PenetrationProcessor {

    private static final double EXIT_STEP = 0.05;
    private static final double MAX_EXIT_DISTANCE = 2.0;
    private static final double CONTINUE_OFFSET = 0.01;

    public PenetrationResult process(FireContext context, ShotResult shotResult, int blocksPenetrated) {
        if (!shotResult.hasHit()) return PenetrationResult.noBlock(blocksPenetrated);

        RayTraceResult rayTraceResult = shotResult.getRayTraceResult();
        Block block = rayTraceResult.getHitBlock();

        if (block == null) return PenetrationResult.noBlock(blocksPenetrated);

        PenetrationTemplate penetration = context.getTemplate().getPenetration();
        int maxBlocks = (int) Math.floor(penetration.getWall());

        if (blocksPenetrated >= maxBlocks) {
            return PenetrationResult.stopped(blocksPenetrated);
        }

        if (!penetration.getBlocks().contains(block.getType())) {
            return PenetrationResult.stopped(blocksPenetrated);
        }

        Location hitLocation = shotResult.getHitLocation();

        if (hitLocation == null) return PenetrationResult.stopped(blocksPenetrated);

        Vector direction = shotResult.getDirection().clone().normalize();
        Location exitLocation = findExitLocation(hitLocation, direction, block);

        if (exitLocation == null) {
            return PenetrationResult.stopped(blocksPenetrated);
        }

        int newBlocksPenetrated = blocksPenetrated + 1;

        double traveledDistance = shotResult.getOrigin().distance(exitLocation);
        double remainingDistance = shotResult.getRemainingDistance() - traveledDistance;

        if (remainingDistance <= 0.0) return PenetrationResult.stopped(newBlocksPenetrated);

        Location nextOrigin = exitLocation.clone().add(direction.clone().multiply(CONTINUE_OFFSET));

        RayTraceResult nextRayTrace = nextOrigin.getWorld().rayTrace(
                nextOrigin,
                direction,
                remainingDistance,
                FluidCollisionMode.NEVER,
                true,
                0.1,
                entity -> entity != context.getPlayer()
        );

//        if (nextRayTrace == null) {
//            Bukkit.getLogger().info("[DEBUG-PEN] Next ray trace hit nothing");
//        } else {
//            Bukkit.getLogger().info("[DEBUG-PEN] Next hit block: " + (nextRayTrace.getHitBlock() == null ? "null" : nextRayTrace.getHitBlock().getType()));
//            Bukkit.getLogger().info("[DEBUG-PEN] Next hit entity: " + (nextRayTrace.getHitEntity() == null ? "null" : nextRayTrace.getHitEntity().getType()));
//        }

        ShotResult nextShot = new ShotResult(nextOrigin, direction, remainingDistance, nextRayTrace);
        return PenetrationResult.penetrated(nextShot, newBlocksPenetrated);
    }

    private Location findExitLocation(Location hitLocation, Vector direction, Block hitBlock) {
        for (double distance = EXIT_STEP; distance <= MAX_EXIT_DISTANCE; distance += EXIT_STEP) {
            Location location = hitLocation.clone().add(direction.clone().multiply(distance));

            if (!isSameBlock(location.getBlock(), hitBlock)) return location;
        }

        return null;
    }

    private boolean isSameBlock(Block first, Block second) {
        return first.getWorld().equals(second.getWorld()) && first.getX() == second.getX() && first.getY() == second.getY() && first.getZ() == second.getZ();
    }
}

//public final class PenetrationProcessor {
//    private static final double CONTINUE_OFFSET = 0.001;
//
//    public PenetrationResult process(FireContext context, ShotResult shotResult, int blocksPenetrated) {
//        if (!shotResult.hasHit()) {
//            return PenetrationResult.noBlock(blocksPenetrated);
//        }
//
//        RayTraceResult rayTraceResult = shotResult.getRayTraceResult();
//        Block block = rayTraceResult.getHitBlock();
//
//        if (block == null) {
//            return PenetrationResult.noBlock(blocksPenetrated);
//        }
//
//        PenetrationTemplate penetration = context.getTemplate().getPenetration();
//        int maxBlocks = (int) Math.floor(penetration.getWall());
//
//        if (maxBlocks <= blocksPenetrated) {
//            return PenetrationResult.stopped(blocksPenetrated);
//        }
//
//        if (!penetration.getBlocks().contains(block.getType())) {
//            return PenetrationResult.stopped(blocksPenetrated);
//        }
//
//        Location hitLocation = shotResult.getHitLocation();
//
//        if (hitLocation == null) {
//            return PenetrationResult.stopped(blocksPenetrated);
//        }
//
//        int newBlocksPenetrated = blocksPenetrated + 1;
//
//        double traveledDistance = shotResult.getOrigin().distance(hitLocation);
//        double remainingDistance = shotResult.getRemainingDistance() - traveledDistance;
//
//        if (remainingDistance <= 0.0) {
//            return PenetrationResult.stopped(newBlocksPenetrated);
//        }
//
//        Location nextOrigin = hitLocation.clone().add(shotResult.getDirection().clone().multiply(CONTINUE_OFFSET));
//
//        RayTraceResult nextRayTrace = nextOrigin.getWorld().rayTrace(
//                nextOrigin,
//                shotResult.getDirection(),
//                remainingDistance,
//                FluidCollisionMode.NEVER,
//                true,
//                0.1,
//                entity -> entity != context.getPlayer()
//        );
//
//        ShotResult nextShot = new ShotResult(nextOrigin, shotResult.getDirection(), remainingDistance, nextRayTrace);
//        return PenetrationResult.penetrated(nextShot, newBlocksPenetrated);
//    }
//}