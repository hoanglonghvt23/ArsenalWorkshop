package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import org.bukkit.Server;
import org.bukkit.World;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Reference-counted plugin chunk tickets, so two operations on the same chunk cannot release each other's ticket.
 */
public final class ChunkTicketManager {
    private record ChunkKey(UUID worldId, int x, int z) {
    }

    private final ArsenalWorkshop plugin;
    private final Server server;
    private final Map<ChunkKey, Integer> counts = new HashMap<>();

    public ChunkTicketManager(ArsenalWorkshop plugin, Server server) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.server = Objects.requireNonNull(server, "server");
    }

    public void acquire(World world, int chunkX, int chunkZ) {
        ChunkKey key = new ChunkKey(world.getUID(), chunkX, chunkZ);
        int count = counts.merge(key, 1, Integer::sum);

        if (count == 1) world.addPluginChunkTicket(chunkX, chunkZ, plugin);
    }

    public void release(UUID worldId, int chunkX, int chunkZ) {
        ChunkKey key = new ChunkKey(worldId, chunkX, chunkZ);
        Integer count = counts.get(key);

        if (count == null) return;

        if (count > 1) {
            counts.put(key, count - 1);
            return;
        }

        counts.remove(key);

        World world = server.getWorld(worldId);
        if (world != null) world.removePluginChunkTicket(chunkX, chunkZ, plugin);
    }

    public void releaseAll() {
        for (ChunkKey key : counts.keySet()) {
            World world = server.getWorld(key.worldId());
            if (world != null) world.removePluginChunkTicket(key.x(), key.z(), plugin);
        }

        counts.clear();
    }
}
