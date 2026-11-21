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

        for (int x = cx - range; x <= cx + range; x++) {
            for (int y = Math.max(world.getMinHeight(), cy - range); y <= Math.min(world.getMaxHeight() - 1, cy + range); y++) {
                for (int z = cz - range; z <= cz + range; z++) {
                    double dx = x + 0.5 - origin.getX();
                    double dy = y + 0.5 - origin.getY();
                    double dz = z + 0.5 - origin.getZ();
                    double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (distance > radius) continue;

                    Block block = world.getBlockAt(x, y, z);
                    if (!isBreakable(block)) continue;

                    double limit = template.maxBlastResistance() * (1.0 - (1.0 - EDGE_STRENGTH) * (distance / radius));
                    if (block.getType().getBlastResistance() > limit) continue;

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
        return !(block.getState() instanceof Container);
    }
}
