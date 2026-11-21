package me.model.arsenalWorkshop.airsupport;

import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.SupplyDropDefinition;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.HeightMap;
import org.bukkit.Server;
import org.bukkit.World;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * Drives periodic automatic supply drops from the central AirSupport tick (no task of its own).
 * An attempt is deferred while the target world has no online player, and a failed search gives up
 * after the configured number of tries instead of looping.
 */
public final class AutoSupplyDropPlanner {
    private final Server server;
    private final SchedulerManager schedulerManager;
    private final AirSupportService service;
    private final Logger logger;

    private AirSupportSettings.AutoDrop config;
    private int remainingTicks;
    private boolean attemptInFlight;
    private boolean missingWorldLogged;
    private long generation;

    public AutoSupplyDropPlanner(Server server, SchedulerManager schedulerManager, AirSupportService service, Logger logger) {
        this.server = Objects.requireNonNull(server, "server");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.service = Objects.requireNonNull(service, "service");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Restarts the timer from the given settings and invalidates any in-flight attempt. */
    public void reset(AirSupportSettings settings) {
        generation++;
        attemptInFlight = false;
        missingWorldLogged = false;

        config = settings.autoEnabled() ? settings.auto() : null;
        remainingTicks = config == null ? 0 : config.intervalTicks();
    }

    public void stop() {
        generation++;
        attemptInFlight = false;
        config = null;
    }

    public void tick(int elapsedTicks) {
        if (config == null || attemptInFlight) return;

        if (remainingTicks > 0) {
            remainingTicks -= elapsedTicks;
            if (remainingTicks > 0) return;
        }

        World world = server.getWorld(config.worldName());

        if (world == null) {
            if (!missingWorldLogged) {
                logger.warning("[AirSupport] Automatic supply drops: world '" + config.worldName() + "' is not loaded; will retry next cycle.");
                missingWorldLogged = true;
            }

            remainingTicks = config.intervalTicks();
            return;
        }

        missingWorldLogged = false;

        // Deferred, not skipped: the drop stays due until someone is in the world.
        if (world.getPlayers().isEmpty()) return;

        attemptInFlight = true;
        attempt(world, config, config.maxAttempts(), generation);
    }

    private void attempt(World world, AirSupportSettings.AutoDrop auto, int attemptsLeft, long attemptGeneration) {
        if (attemptsLeft <= 0) {
            logger.info("[AirSupport] Automatic supply drop skipped: no safe location found in " + auto.maxAttempts() + " attempts.");
            finish(auto, attemptGeneration);
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int x = random.nextInt(auto.minX(), auto.maxX() + 1);
        int z = random.nextInt(auto.minZ(), auto.maxZ() + 1);

        // Only chunks inside the administrator-configured area are ever loaded here.
        world.getChunkAtAsync(x >> 4, z >> 4, true).whenComplete((chunk, throwable) -> schedulerManager.runSync(() -> {
            if (attemptGeneration != generation) return;

            if (throwable != null || chunk == null || !tryPlace(world, x, z)) {
                attempt(world, auto, attemptsLeft - 1, attemptGeneration);
                return;
            }

            finish(auto, attemptGeneration);
        }));
    }

    private boolean tryPlace(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return false;

        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING) + 1;

        SupplyDropDefinition definition = service.pickAutoDefinition();

        if (definition == null) {
            logger.warning("[AirSupport] Automatic supply drop skipped: no enabled definition with valid loot has auto: true.");
            return false;
        }

        return service.acceptAuto(world, definition, x, y, z);
    }

    private void finish(AirSupportSettings.AutoDrop auto, long attemptGeneration) {
        if (attemptGeneration != generation) return;

        attemptInFlight = false;
        remainingTicks = auto.intervalTicks();
    }
}
