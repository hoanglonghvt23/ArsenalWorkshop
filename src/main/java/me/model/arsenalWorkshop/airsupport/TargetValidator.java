package me.model.arsenalWorkshop.airsupport;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

import java.util.Objects;

/**
 * Stateless target checks shared by the radios, the auto planner and the final pre-spawn check.
 * Never loads chunks: an unloaded target is reported as invalid.
 */
public final class TargetValidator {

    public record Result(boolean valid, String reason) {
        public static Result ok() {
            return new Result(true, null);
        }

        public static Result fail(String reason) {
            return new Result(false, reason);
        }
    }

    private static final int MIN_FALL_DISTANCE = 2;

    public Result validateSupply(World world, int x, int y, int z, int maxCoordinate, int fallHeight) {
        Result common = validateCommon(world, x, y, z, maxCoordinate);
        if (!common.valid()) return common;

        Block landing = world.getBlockAt(x, y, z);
        Block ground = world.getBlockAt(x, y - 1, z);

        if (!landing.isEmpty()) return Result.fail("The target block is not empty air.");
        if (y - 1 < world.getMinHeight() || !ground.isSolid() || ground.isLiquid()) return Result.fail("There is no solid ground below the target.");
        if (Tag.LEAVES.isTagged(ground.getType())) return Result.fail("The target is on leaves, not stable ground.");

        return validateColumn(world, x, y, z, spawnY(world, y, fallHeight), 0.0);
    }

    public Result validateBomb(World world, int x, int y, int z, int maxCoordinate, int spawnHeight) {
        Result common = validateCommon(world, x, y, z, maxCoordinate);
        if (!common.valid()) return common;

        // The bomb may land on the target block itself, so the ray stops at the target block's top face.
        return validateColumn(world, x, y, z, spawnY(world, y, spawnHeight), 1.0);
    }

    public int spawnY(World world, int targetY, int height) {
        return Math.min(world.getMaxHeight() - 1, targetY + height);
    }

    private Result validateCommon(World world, int x, int y, int z, int maxCoordinate) {
        Objects.requireNonNull(world, "world");

        if (Math.abs(x) > maxCoordinate || Math.abs(z) > maxCoordinate) return Result.fail("Coordinates must be within +/-" + maxCoordinate + ".");
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) return Result.fail("Y must be between " + world.getMinHeight() + " and " + (world.getMaxHeight() - 1) + ".");
        if (!world.getWorldBorder().isInside(new Location(world, x + 0.5, y, z + 0.5))) return Result.fail("The target is outside the world border.");
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return Result.fail("The target area is not loaded. Choose a loaded area.");

        return Result.ok();
    }

    private Result validateColumn(World world, int x, int y, int z, int spawnY, double belowTargetTop) {
        double distance = spawnY - (y + belowTargetTop);

        if (distance < MIN_FALL_DISTANCE) return Result.fail("The target is too close to the build limit.");

        Location from = new Location(world, x + 0.5, spawnY, z + 0.5);
        boolean blocked = world.rayTraceBlocks(from, new Vector(0.0, -1.0, 0.0), distance, FluidCollisionMode.NEVER, true) != null;

        if (blocked) return Result.fail("The target is covered; there is no clear path from above.");

        return Result.ok();
    }
}
