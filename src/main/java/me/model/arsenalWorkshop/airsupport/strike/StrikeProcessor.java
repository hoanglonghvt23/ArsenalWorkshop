package me.model.arsenalWorkshop.airsupport.strike;

import me.model.arsenalWorkshop.airsupport.ChunkTicketManager;
import me.model.arsenalWorkshop.airsupport.TargetValidator;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.runtime.ActiveAirSupportRegistry;
import me.model.arsenalWorkshop.airsupport.runtime.BombOperation;
import me.model.arsenalWorkshop.airsupport.runtime.StrikeOperation;
import me.model.arsenalWorkshop.explosive.ActiveExplosiveRegistry;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.service.ExplosiveService;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * Runs air strikes through the Explosive module. A strike is a schedule of bomb launches (one bomb for SINGLE and
 * CLUSTER, a line for CARPET, random shells for BARRAGE). Gravity, collision, detonation and effects all come from
 * the existing Explosive pipeline; this class only plans the launches, chooses spawn points, draws trails and
 * releases the submunitions of cluster bombs.
 */
public final class StrikeProcessor {
    private static final int MAX_LIFETIME_TICKS = 20 * 60;
    private static final int VOID_MARGIN = 8;

    private final Server server;
    private final ExplosiveService explosiveService;
    private final ActiveExplosiveRegistry activeExplosives;
    private final ActiveAirSupportRegistry registry;
    private final ChunkTicketManager tickets;
    private final TargetValidator validator;
    private final Logger logger;

    public StrikeProcessor(
            Server server,
            ExplosiveService explosiveService,
            ActiveExplosiveRegistry activeExplosives,
            ActiveAirSupportRegistry registry,
            ChunkTicketManager tickets,
            TargetValidator validator,
            Logger logger
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.explosiveService = Objects.requireNonNull(explosiveService, "explosiveService");
        this.activeExplosives = Objects.requireNonNull(activeExplosives, "activeExplosives");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.tickets = Objects.requireNonNull(tickets, "tickets");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Registers the strike; its bombs are launched by {@link #tick} as their delays elapse. */
    public StrikeOperation start(World world, UUID ownerId, AirSupportSettings.Strike strike, int x, int y, int z, double headingRadians) {
        StrikeOperation operation = new StrikeOperation(strike, ownerId, world.getUID(), x, y, z, plan(strike, x, z, headingRadians));
        registry.addStrike(operation);

        return operation;
    }

    private List<StrikeOperation.Launch> plan(AirSupportSettings.Strike strike, int x, int z, double heading) {
        List<StrikeOperation.Launch> launches = new ArrayList<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        switch (strike.pattern()) {
            case SINGLE, CLUSTER -> launches.add(new StrikeOperation.Launch(0, x, z));
            case CARPET -> {
                double dirX = Math.cos(heading);
                double dirZ = Math.sin(heading);

                for (int i = 0; i < strike.count(); i++) {
                    double offset = (i - (strike.count() - 1) / 2.0) * strike.spacing();

                    launches.add(new StrikeOperation.Launch(
                            i * strike.intervalTicks(),
                            (int) Math.floor(x + 0.5 + dirX * offset),
                            (int) Math.floor(z + 0.5 + dirZ * offset)
                    ));
                }
            }
            case BARRAGE -> {
                for (int i = 0; i < strike.count(); i++) {
                    double angle = random.nextDouble(0.0, Math.PI * 2.0);
                    double distance = Math.sqrt(random.nextDouble()) * strike.radius();

                    launches.add(new StrikeOperation.Launch(
                            i * strike.intervalTicks(),
                            (int) Math.floor(x + 0.5 + Math.cos(angle) * distance),
                            (int) Math.floor(z + 0.5 + Math.sin(angle) * distance)
                    ));
                }
            }
        }

        return launches;
    }

    /** @return false once every bomb has been launched and has finished, so the strike is over. */
    public boolean tick(StrikeOperation operation, int elapsedTicks) {
        World world = server.getWorld(operation.getWorldId());

        if (world == null) {
            for (UUID bombId : List.copyOf(operation.getBombIds())) {
                BombOperation bomb = registry.getBomb(bombId);
                if (bomb == null) continue;

                ExplosiveRuntime runtime = activeExplosives.get(bombId);
                if (runtime != null && runtime.isActive()) runtime.cancel();

                finishBomb(operation, bomb);
            }

            return false;
        }

        operation.advance(elapsedTicks);

        StrikeOperation.Launch launch;

        while ((launch = operation.pollDue()) != null) {
            AirSupportSettings.Strike strike = operation.getStrike();

            launchBomb(world, operation, strike.explosiveId(), strike.trail(), strike.cluster(), launch.x(), launch.z());
        }

        for (UUID bombId : List.copyOf(operation.getBombIds())) {
            BombOperation bomb = registry.getBomb(bombId);

            if (bomb == null) {
                operation.getBombIds().remove(bombId);
                continue;
            }

            if (!tickBomb(world, operation, bomb, elapsedTicks)) finishBomb(operation, bomb);
        }

        return !operation.allLaunched() || !operation.getBombIds().isEmpty();
    }

    private void launchBomb(World world, StrikeOperation operation, String explosiveId, AirSupportSettings.Trail trail, AirSupportSettings.Cluster cluster, int x, int z) {
        AirSupportSettings.Strike strike = operation.getStrike();

        double spawnY = validator.spawnY(world, operation.getTargetY(), strike.spawnHeight());
        Location spawn = new Location(world, x + 0.5, spawnY, z + 0.5);

        if (!world.getWorldBorder().isInside(spawn) || !world.getBlockAt(x, (int) spawnY, z).isPassable()) {
            logger.fine("[AirSupport] Skipped a bomb of strike '" + strike.id() + "' at " + x + ", " + z + ": no clear spawn point.");
            return;
        }

        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        tickets.acquire(world, chunkX, chunkZ);

        ExplosiveRuntime runtime;

        try {
            runtime = explosiveService.spawnExplosive(
                    operation.getOwnerId(),
                    explosiveId,
                    spawn,
                    new ItemStack(strike.visualMaterial()),
                    new Vector(0.0, -strike.initialSpeed(), 0.0),
                    true
            );
        } catch (RuntimeException exception) {
            tickets.release(world.getUID(), chunkX, chunkZ);
            logger.warning("[AirSupport] Could not spawn a bomb of strike '" + strike.id() + "': " + exception.getMessage());
            return;
        }

        double releaseY = cluster == null ? 0.0 : operation.getTargetY() + cluster.releaseHeight();

        registry.addBomb(new BombOperation(runtime.getRuntimeId(), operation.getId(), world.getUID(), chunkX, chunkZ, trail, cluster, releaseY));
        operation.getBombIds().add(runtime.getRuntimeId());
    }

    private boolean tickBomb(World world, StrikeOperation operation, BombOperation bomb, int elapsedTicks) {
        ExplosiveRuntime runtime = activeExplosives.get(bomb.getExplosiveRuntimeId());

        if (runtime == null || runtime.isTerminal()) return false;

        // Safety net: a bomb that falls into the void or never lands must not live forever.
        boolean expired = bomb.advanceAge(elapsedTicks) > MAX_LIFETIME_TICKS || runtime.getY() < world.getMinHeight() - VOID_MARGIN;

        if (expired) {
            if (runtime.isActive()) runtime.cancel();
            removeVisual(world, runtime);
            return false;
        }

        AirSupportSettings.Cluster cluster = bomb.getPendingCluster();

        if (cluster != null && runtime.getY() <= bomb.getReleaseY()) {
            releaseCluster(world, operation, bomb, runtime, cluster);
            return false;
        }

        AirSupportSettings.Trail trail = bomb.getTrail();

        if (trail.count() > 0 && bomb.advanceTrail(elapsedTicks)) {
            world.spawnParticle(trail.particle(), runtime.getX(), runtime.getY(), runtime.getZ(), trail.count(), 0.1, 0.1, 0.1, 0.0);
        }

        return true;
    }

    /** The parent bomb bursts in mid-air without its own effects and scatters its submunitions. */
    private void releaseCluster(World world, StrikeOperation operation, BombOperation parent, ExplosiveRuntime runtime, AirSupportSettings.Cluster cluster) {
        parent.markReleased();

        Location origin = new Location(world, runtime.getX(), runtime.getY(), runtime.getZ());

        if (runtime.isActive()) runtime.cancel();
        removeVisual(world, runtime);

        world.spawnParticle(Particle.EXPLOSION, origin, 3, 0.5, 0.5, 0.5, 0.0);
        world.playSound(origin, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 4.0f, 0.7f);

        AirSupportSettings.Strike strike = operation.getStrike();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int chunkX = origin.getBlockX() >> 4;
        int chunkZ = origin.getBlockZ() >> 4;

        for (int i = 0; i < cluster.count(); i++) {
            double angle = random.nextDouble(0.0, Math.PI * 2.0);
            double speed = random.nextDouble(cluster.spread() * 0.4, cluster.spread());
            Vector velocity = new Vector(Math.cos(angle) * speed, -random.nextDouble(0.05, 0.25), Math.sin(angle) * speed);

            tickets.acquire(world, chunkX, chunkZ);

            try {
                ExplosiveRuntime submunition = explosiveService.spawnExplosive(
                        operation.getOwnerId(),
                        cluster.explosiveId(),
                        origin.clone(),
                        new ItemStack(strike.visualMaterial()),
                        velocity,
                        true
                );

                registry.addBomb(new BombOperation(submunition.getRuntimeId(), operation.getId(), world.getUID(), chunkX, chunkZ, strike.trail(), null, 0.0));
                operation.getBombIds().add(submunition.getRuntimeId());
            } catch (RuntimeException exception) {
                tickets.release(world.getUID(), chunkX, chunkZ);
                logger.warning("[AirSupport] Could not spawn a cluster submunition of strike '" + strike.id() + "': " + exception.getMessage());
                return;
            }
        }
    }

    private void finishBomb(StrikeOperation operation, BombOperation bomb) {
        tickets.release(bomb.getWorldId(), bomb.getChunkX(), bomb.getChunkZ());
        registry.removeBomb(bomb.getExplosiveRuntimeId());
        operation.getBombIds().remove(bomb.getExplosiveRuntimeId());
    }

    private void removeVisual(World world, ExplosiveRuntime runtime) {
        Entity visual = world.getEntity(runtime.getVisualEntityId());
        if (visual != null) visual.remove();
    }
}
