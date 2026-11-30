package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.TerrainEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.ExplosionResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Breaks blocks in a sphere around the detonation. The candidate list goes through a BlockExplodeEvent first, so
 * protection plugins (WorldGuard, claims) can veto blocks the same way they do for TNT.
 */
public final class TerrainEffectProcessor implements ExplosiveEffectProcessor<TerrainEffectTemplate> {
    /** The blast resistance limit at the edge of the radius, relative to the center. */
    private static final double EDGE_STRENGTH = 0.35;

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.TERRAIN;
    }

    @Override
    public void process(ExplosiveEffectContext context, TerrainEffectTemplate template) {
        World world = context.world();
        Location origin = context.origin();

        double radius = template.radius();
        int range = (int) Math.ceil(radius);
        int cx = origin.getBlockX();
        int cy = origin.getBlockY();
        int cz = origin.getBlockZ();

        List<Block> blocks = new ArrayList<>();

        double radiusSquared = radius * radius;
        int minY = Math.max(world.getMinHeight(), cy - range);
        int maxY = Math.min(world.getMaxHeight() - 1, cy + range);

        for (int x = cx - range; x <= cx + range; x++) {
            double dx = x + 0.5 - origin.getX();
            double dx2 = dx * dx;
            if (dx2 > radiusSquared) continue;

            for (int z = cz - range; z <= cz + range; z++) {
                double dz = z + 0.5 - origin.getZ();
                double dxz2 = dx2 + dz * dz;
                if (dxz2 > radiusSquared) continue;

                // Never load chunks from a blast: an unloaded chunk would be read synchronously on the main thread.
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

                for (int y = minY; y <= maxY; y++) {
                    double dy = y + 0.5 - origin.getY();
                    double distSquared = dxz2 + dy * dy;
                    if (distSquared > radiusSquared) continue;

                    Block block = world.getBlockAt(x, y, z);
                    Material type = block.getType();
                    // Cheap checks first; the container check (tile entity lookup) runs only for blocks that survive them.
                    if (type.isAir() || type.getHardness() < 0.0F) continue;

                    double distance = Math.sqrt(distSquared);
                    double limit = template.maxBlastResistance() * (1.0 - (1.0 - EDGE_STRENGTH) * (distance / radius));
                    if (type.getBlastResistance() > limit) continue;

                    if (!isBreakable(block)) continue;

                    blocks.add(block);
                }
            }
        }

        if (blocks.isEmpty()) return;

        Block originBlock = world.getBlockAt(cx, cy, cz);
        BlockExplodeEvent event = new BlockExplodeEvent(originBlock, originBlock.getState(), blocks, 1.0F, ExplosionResult.DESTROY);
        context.server().getPluginManager().callEvent(event);
        if (event.isCancelled()) return;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Block block : event.blockList()) {
            if (!isBreakable(block)) continue;

            if (template.dropChance() > 0.0 && random.nextDouble() < template.dropChance()) {
                block.breakNaturally();
            } else {
                block.setType(Material.AIR, true);
            }
        }
    }

    private boolean isBreakable(Block block) {
        Material type = block.getType();
        if (type.isAir() || block.isLiquid()) return false;
        if (type.getHardness() < 0.0F) return false; // bedrock, barrier, end portal frame, ...
        // Containers would spill or delete player items, so they survive like they would under a protection plugin.
        // getState(false) skips the snapshot copy of the tile entity, we only need the type.
        return !(block.getState(false) instanceof Container);
    }
}
