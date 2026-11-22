package me.model.arsenalWorkshop.airsupport.supply;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.airsupport.ChunkTicketManager;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.BlockKey;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns the lifecycle of landed supply chests. A chest is only ever removed when it is tracked here,
 * is still a chest, and carries this drop's PDC marker, so unrelated blocks are never touched.
 */
public final class SupplyChestManager {
    private final Server server;
    private final ActiveAirSupportRegistry registry;
    private final ChunkTicketManager tickets;
    private final NamespacedKey ownerKey;

    public SupplyChestManager(ArsenalWorkshop plugin, ActiveAirSupportRegistry registry, ChunkTicketManager tickets) {
        this.server = Objects.requireNonNull(plugin, "plugin").getServer();
        this.registry = Objects.requireNonNull(registry, "registry");
        this.tickets = Objects.requireNonNull(tickets, "tickets");
        this.ownerKey = new NamespacedKey(plugin, "airsupport_drop");
    }

    public NamespacedKey getOwnerKey() {
        return ownerKey;
    }

    /** Periodic verification of a landed chest: forgets it when gone, removes it when empty. */
    public void tick(SupplyDropRuntime drop, int elapsedTicks) {
        renderSmoke(drop, elapsedTicks);

        if (!drop.advanceCheck(elapsedTicks)) return;

        World world = server.getWorld(drop.getWorldId());

        if (world == null) {
            registry.removeDrop(drop.getId());
            drop.markRemoved();
            return;
        }

        if (!world.isChunkLoaded(drop.getX() >> 4, drop.getZ() >> 4)) return;

        Block block = world.getBlockAt(drop.getX(), drop.getLandingY(), drop.getZ());

        if (!isOwnedChest(block, drop)) {
            forget(drop);
            return;
        }

        Chest chest = (Chest) block.getState(false);

        if (!chest.getBlockInventory().getViewers().isEmpty()) return;
        if (!chest.getBlockInventory().isEmpty()) return;

        block.setType(Material.AIR, false);
        forget(drop);
    }

    /** Colored smoke column above a landed chest so players can spot it from far away. */
    private void renderSmoke(SupplyDropRuntime drop, int elapsedTicks) {
        SupplyDropDefinition.Smoke smoke = drop.getDefinition().smoke();
        if (smoke == null || !drop.advanceSmoke(elapsedTicks)) return;

        World world = server.getWorld(drop.getWorldId());
        if (world == null || !world.isChunkLoaded(drop.getX() >> 4, drop.getZ() >> 4)) return;

        Particle.DustOptions dust = new Particle.DustOptions(smoke.color(), 3.0f);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < 4; i++) {
            world.spawnParticle(Particle.DUST, drop.getX() + 0.5, drop.getLandingY() + 1.0 + random.nextDouble(0.0, 12.0), drop.getZ() + 0.5,
                    1, 0.25, 0.0, 0.25, 0.0, dust, true);
        }
    }

    /** Admin removal of a tracked drop, falling or landed. Contents of a landed chest are discarded. */
    public boolean remove(SupplyDropRuntime drop) {
        World world = server.getWorld(drop.getWorldId());

        if (world != null) {
            if (drop.isFalling()) {
                for (UUID visualId : drop.getVisualEntityIds()) {
                    Entity visual = world.getEntity(visualId);
                    if (visual != null) visual.remove();
                }
            } else if (world.isChunkLoaded(drop.getX() >> 4, drop.getZ() >> 4)) {
                Block block = world.getBlockAt(drop.getX(), drop.getLandingY(), drop.getZ());

                if (isOwnedChest(block, drop)) {
                    ((Chest) block.getState(false)).getBlockInventory().clear();
                    block.setType(Material.AIR, false);
                }
            }
        }

        forget(drop);
        return true;
    }

    public void releaseTicketOf(SupplyDropRuntime drop) {
        if (drop.releaseTicket()) tickets.release(drop.getWorldId(), drop.getX() >> 4, drop.getZ() >> 4);
    }

    public void forget(SupplyDropRuntime drop) {
        releaseTicketOf(drop);

        drop.markRemoved();
        registry.removeDrop(drop.getId());
    }

    public SupplyDropRuntime find(Block block) {
        return registry.getDropAt(BlockKey.of(block));
    }

    public boolean isOwnedChest(Block block, SupplyDropRuntime drop) {
        if (block.getType() != Material.CHEST) return false;

        BlockState state = block.getState(false);

        if (!(state instanceof Chest chest)) return false;

        String owner = chest.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);

        return drop.getId().toString().equals(owner);
    }
}
