package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.effect.FireEffectTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveEffectType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Fire;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockIgniteEvent;

public final class FireEffectProcessor implements ExplosiveEffectProcessor<FireEffectTemplate> {

    private static final int SEARCH_UP = 3;
    private static final int SEARCH_DOWN = 4;
    private static final int FIRE_AGE_OFFSET = 2;

    @Override
    public ExplosiveEffectType getType() {
        return ExplosiveEffectType.FIRE;
    }

    @Override
    public void process(ExplosiveEffectContext context, FireEffectTemplate template) {
        World world = context.world();
        Location origin = context.origin();

        int radius = (int) Math.ceil(template.radius());
        double radiusSquared = template.radius() * template.radius();

        int centerX = origin.getBlockX();
        int centerY = origin.getBlockY();
        int centerZ = origin.getBlockZ();

        Player owner = context.ownerId() == null ? null : context.server().getPlayer(context.ownerId());

        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                double dx = x + 0.5 - origin.getX();
                double dz = z + 0.5 - origin.getZ();

                if (dx * dx + dz * dz > radiusSquared) continue;

                Block fireBlock = findFirePosition(world, x, centerY, z);
                if (fireBlock == null) continue;

                // Lets protection plugins veto, as the flamethrower does.
                BlockIgniteEvent event = new BlockIgniteEvent(fireBlock, BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL, owner);
                context.server().getPluginManager().callEvent(event);
                if (!event.isCancelled()) placeFire(fireBlock);
            }
        }
    }

    private void placeFire(Block block) {
        block.setType(Material.FIRE, false);

        if (!(block.getBlockData() instanceof Fire fire)) return;

        fire.setAge(Math.max(0, fire.getMaximumAge() - FIRE_AGE_OFFSET));
        block.setBlockData(fire, false);
    }

    private Block findFirePosition(World world, int x, int centerY, int z) {
        for (int y = centerY + SEARCH_UP; y >= centerY - SEARCH_DOWN; y--) {
            Block ground = world.getBlockAt(x, y, z);
            Block above = world.getBlockAt(x, y + 1, z);

            if (!ground.getType().isSolid()) continue;
            if (!above.getType().isAir()) continue;

            return above;
        }

        return null;
    }
}