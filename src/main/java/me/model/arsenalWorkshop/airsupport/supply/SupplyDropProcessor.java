package me.model.arsenalWorkshop.airsupport.supply;

import me.model.arsenalWorkshop.airsupport.TargetValidator;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.BlockKey;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Simulates the fall of a supply chest and converts it into a regular chest on landing.
 * Driven by the central AirSupport tick; creates no tasks of its own.
 */
public final class SupplyDropProcessor {
    private static final int MAX_TELEPORT_DURATION = 59;

    private final Server server;
    private final ActiveAirSupportRegistry registry;
    private final SupplyChestManager chestManager;
    private final SupplyLootService lootService;
    private final TargetValidator validator;
    private final Logger logger;

    public SupplyDropProcessor(
            Server server,
            ActiveAirSupportRegistry registry,
            SupplyChestManager chestManager,
            SupplyLootService lootService,
            TargetValidator validator,
            Logger logger
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.chestManager = Objects.requireNonNull(chestManager, "chestManager");
        this.lootService = Objects.requireNonNull(lootService, "lootService");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Spawns the falling chest above an already validated landing block. */
    public SupplyDropRuntime spawn(World world, int x, int y, int z, SupplyDropDefinition definition, AirSupportSettings settings) {
        AirSupportSettings.SupplyDrop supply = settings.supply();
        int startY = validator.spawnY(world, y, supply.fallHeight());

        BlockDisplay display = spawnDisplay(world, x, startY, z, Material.CHEST, settings.tickIntervalTicks());

        List<UUID> visuals = new ArrayList<>();
        visuals.add(display.getUniqueId());

        double fallSpeed = supply.fallSpeed();

        if (definition.parachute()) {
            spawnParachute(world, x, startY, z, supply.parachute().material(), settings.tickIntervalTicks(), visuals);
            fallSpeed = supply.parachute().fallSpeed();
        }

        String landedMessage = null;

        if (definition.announceLanding()) {
            landedMessage = ChatColor.translateAlternateColorCodes('&', settings.messages().supplyLanded()
                    .replace("{name}", definition.displayName())
                    .replace("{x}", String.valueOf(x))
                    .replace("{y}", String.valueOf(y))
                    .replace("{z}", String.valueOf(z)));
        }

        return new SupplyDropRuntime(
                definition,
                world.getUID(),
                x,
                y,
                z,
                startY,
                visuals,
                fallSpeed,
                supply.trail(),
                supply.chestCheckTicks(),
                landedMessage
        );
    }

    private BlockDisplay spawnDisplay(World world, int x, int y, int z, Material material, int tickInterval) {
        return world.spawn(new Location(world, x, y, z), BlockDisplay.class, entity -> {
            entity.setBlock(material.createBlockData());
            entity.setPersistent(false);
            entity.setInvulnerable(true);
            entity.setGravity(false);
            entity.setTeleportDuration(Math.min(tickInterval, MAX_TELEPORT_DURATION));
        });
    }

    /** A flat canopy above the chest plus four thin ropes. All parts follow the chest by being teleported with it. */
    private void spawnParachute(World world, int x, int y, int z, Material material, int tickInterval, List<UUID> visuals) {
        BlockDisplay canopy = spawnDisplay(world, x, y, z, material, tickInterval);
        canopy.setTransformation(new Transformation(new Vector3f(-1.0f, 2.2f, -1.0f), new AxisAngle4f(), new Vector3f(3.0f, 0.25f, 3.0f), new AxisAngle4f()));
        visuals.add(canopy.getUniqueId());

        float[][] corners = {{-0.9f, -0.9f}, {1.85f, -0.9f}, {-0.9f, 1.85f}, {1.85f, 1.85f}};

        for (float[] corner : corners) {
            BlockDisplay rope = spawnDisplay(world, x, y, z, Material.WHITE_CONCRETE, tickInterval);
            rope.setTransformation(new Transformation(new Vector3f(corner[0], 1.0f, corner[1]), new AxisAngle4f(), new Vector3f(0.05f, 1.25f, 0.05f), new AxisAngle4f()));
            visuals.add(rope.getUniqueId());
        }
    }

    public void tickFalling(SupplyDropRuntime drop, int elapsedTicks) {
        if (!drop.isFalling()) return;

        World world = server.getWorld(drop.getWorldId());

        if (world == null) {
            chestManager.forget(drop);
            return;
        }

        double nextY = drop.getCurrentY() - drop.getFallSpeed() * elapsedTicks;

        if (nextY <= drop.getLandingY()) {
            land(world, drop);
            return;
        }

        drop.setCurrentY(nextY);

        Location next = new Location(world, drop.getX(), nextY, drop.getZ());
        Entity chestVisual = world.getEntity(drop.getVisualEntityIds().get(0));

        if (chestVisual == null) {
            // The visual vanished (for example removed by another plugin); the drop is still delivered.
            land(world, drop);
            return;
        }

        for (UUID visualId : drop.getVisualEntityIds()) {
            Entity visual = world.getEntity(visualId);
            if (visual != null) visual.teleport(next);
        }

        AirSupportSettings.Trail trail = drop.getTrail();

        if (trail.count() > 0 && drop.advanceTrail(elapsedTicks)) {
            world.spawnParticle(trail.particle(), drop.getX() + 0.5, nextY + 0.5, drop.getZ() + 0.5, trail.count(), 0.2, 0.2, 0.2, 0.0);
        }
    }

    private void land(World world, SupplyDropRuntime drop) {
        removeVisual(world, drop);

        // Guards against a repeated landing callback: only the first transition may place the chest and roll loot.
        if (!drop.markLanded()) return;

        Block block = world.getBlockAt(drop.getX(), drop.getLandingY(), drop.getZ());
        Block ground = block.getRelative(0, -1, 0);

        if (!world.isChunkLoaded(drop.getX() >> 4, drop.getZ() >> 4) || !block.isEmpty() || !ground.isSolid()) {
            logger.warning("[AirSupport] Supply drop " + shortId(drop) + " lost: landing spot at " + describe(drop) + " is no longer valid.");
            chestManager.forget(drop);
            return;
        }

        block.setType(Material.CHEST, false);

        if (!(block.getState(false) instanceof Chest chest)) {
            block.setType(Material.AIR, false);
            logger.severe("[AirSupport] Supply drop " + shortId(drop) + " lost: block at " + describe(drop) + " did not become a chest.");
            chestManager.forget(drop);
            return;
        }

        chest.getPersistentDataContainer().set(chestManager.getOwnerKey(), PersistentDataType.STRING, drop.getId().toString());
        chest.update(true, false);

        Chest placed = (Chest) block.getState(false);

        if (lootService.fill(placed.getBlockInventory(), drop.getDefinition()) == 0) {
            block.setType(Material.AIR, false);
            logger.severe("[AirSupport] Supply drop " + shortId(drop) + " removed: no loot could be generated for '" + drop.getDefinition().id() + "'.");
            chestManager.forget(drop);
            return;
        }

        registry.indexChest(BlockKey.of(block), drop.getId());
        drop.requestCheck();

        if (drop.getDefinition().smoke() != null) drop.startSmoke(drop.getDefinition().smoke().durationTicks());

        if (drop.getLandedMessage() != null) {
            for (Player player : server.getOnlinePlayers()) player.sendMessage(drop.getLandedMessage());
        }

        // The chunk may unload now; the chest is persisted with the world.
        chestManager.releaseTicketOf(drop);
    }

    private void removeVisual(World world, SupplyDropRuntime drop) {
        for (UUID visualId : drop.getVisualEntityIds()) {
            Entity visual = world.getEntity(visualId);
            if (visual != null) visual.remove();
        }
    }

    private String shortId(SupplyDropRuntime drop) {
        return drop.getId().toString().substring(0, 8);
    }

    private String describe(SupplyDropRuntime drop) {
        return drop.getX() + ", " + drop.getLandingY() + ", " + drop.getZ();
    }
}
