package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.data.ShotResult;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class BlockImpactProcessor {

    private static final float CRACK_PROGRESS = 0.35F;
    private static final double VIEW_DISTANCE = 64.0;

    // The crack is a constant progress value, so re-sending it for the same block is wasted packets.
    private static final long RESEND_INTERVAL_MILLIS = 1000L;
    private static final int PURGE_THRESHOLD = 1024;

    private final Map<Long, Long> lastSent = new HashMap<>();

    public void process(ShotResult shotResult) {
        Objects.requireNonNull(shotResult, "shotResult");

        RayTraceResult rayTraceResult = shotResult.getRayTraceResult();
        if (rayTraceResult == null) return;

        Block block = rayTraceResult.getHitBlock();
        if (block == null) return;

        World world = block.getWorld();
        int sourceId = createSourceId(block, world);
        long now = System.currentTimeMillis();

        Long previous = lastSent.get(blockKey(block, world));
        if (previous != null && now - previous < RESEND_INTERVAL_MILLIS) return;

        lastSent.put(blockKey(block, world), now);
        if (lastSent.size() > PURGE_THRESHOLD) lastSent.values().removeIf(time -> now - time >= RESEND_INTERVAL_MILLIS);

        Location location = block.getLocation();

        // Only players near the block are looked up, instead of scanning every player in the world per shot.
        for (Player player : world.getNearbyPlayers(location, VIEW_DISTANCE)) {
            player.sendBlockDamage(location, CRACK_PROGRESS, sourceId);
        }
    }

    // A hash collision here only means one crack packet is skipped, never a wrong block.
    private long blockKey(Block block, World world) {
        return block.getBlockKey() * 31L + world.getUID().hashCode();
    }

    private int createSourceId(Block block, World world) {
        int hash = 17;
        hash = 31 * hash + block.getX();
        hash = 31 * hash + block.getY();
        hash = 31 * hash + block.getZ();
        hash = 31 * hash + world.getUID().hashCode();
        return hash;
    }
}
