package me.model.arsenalWorkshop.explosive;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.data.PersistentEffectRuntime;
import me.model.arsenalWorkshop.explosive.data.SmokeEffectRuntime;
import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import me.model.arsenalWorkshop.explosive.processor.ExplosivePhysicsProcessor;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public final class ExplosiveScheduler {
    private final Server server;
    private final SchedulerManager schedulerManager;
    private final ActiveExplosiveRegistry activeExplosiveRegistry;
    private final ActivePersistentEffectRegistry persistentEffectRegistry;
    private final ExplosivePhysicsProcessor physicsProcessor;
    private final ExplosiveDetonationProcessor detonationProcessor;
    private final int updateIntervalTicks;

    private BukkitTask task;

    public ExplosiveScheduler(
            Server server,
            SchedulerManager schedulerManager,
            ActiveExplosiveRegistry activeExplosiveRegistry,
            ActivePersistentEffectRegistry persistentEffectRegistry,
            ExplosivePhysicsProcessor physicsProcessor,
            ExplosiveDetonationProcessor detonationProcessor,
            int updateIntervalTicks
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.activeExplosiveRegistry = Objects.requireNonNull(activeExplosiveRegistry, "activeExplosiveRegistry");
        this.persistentEffectRegistry = Objects.requireNonNull(persistentEffectRegistry, "persistentEffectRegistry");
        this.physicsProcessor = Objects.requireNonNull(physicsProcessor, "physicsProcessor");
        this.detonationProcessor = Objects.requireNonNull(detonationProcessor, "detonationProcessor");

        if (updateIntervalTicks <= 0) throw new IllegalArgumentException("updateIntervalTicks must be > 0");

        this.updateIntervalTicks = updateIntervalTicks;
    }

    public void start() {
        if (task != null) return;

        task = schedulerManager.runTimer(this::tick, 1L, updateIntervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }

        for (ExplosiveRuntime runtime : activeExplosiveRegistry.values()) removeVisual(runtime);

        activeExplosiveRegistry.clear();
        persistentEffectRegistry.clear();
    }

    private void tick() {
        updateExplosives();
        updatePersistentEffects();
    }

    private void updateExplosives() {
        for (ExplosiveRuntime runtime : activeExplosiveRegistry.values()) {
            if (!runtime.isActive()) continue;

            physicsProcessor.update(runtime, updateIntervalTicks);

            if (!runtime.isActive()) {
                if (runtime.isTerminal()) removeVisual(runtime);
                continue;
            }

            if (runtime.advanceFuse(updateIntervalTicks)) detonationProcessor.detonate(runtime);

            if (runtime.isTerminal()) removeVisual(runtime);
        }

        activeExplosiveRegistry.removeTerminal();
    }

    private void updatePersistentEffects() {
        for (PersistentEffectRuntime runtime : persistentEffectRegistry.values()) {
            World world = server.getWorld(runtime.getWorldId());

            if (world == null) {
                runtime.cancel();
                continue;
            }

            if (runtime instanceof SmokeEffectRuntime smokeRuntime) updateSmoke(world, smokeRuntime);
        }

        persistentEffectRegistry.removeExpired();
    }

    private void updateSmoke(World world, SmokeEffectRuntime runtime) {
        if (!runtime.advanceAndShouldRender(updateIntervalTicks)) return;

        SmokeEffectTemplate template = runtime.getTemplate();
        double radius = runtime.getCurrentRadius();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < template.particleCount(); i++) {
            double angle = random.nextDouble(0.0, Math.PI * 2.0);
            double distance = Math.sqrt(random.nextDouble()) * radius;

            double x = runtime.getX() + Math.cos(angle) * distance;
            double y = runtime.getY() + random.nextDouble(0.0, template.height());
            double z = runtime.getZ() + Math.sin(angle) * distance;

            world.spawnParticle(template.particle(), x, y, z, 1, 0.15, 0.15, 0.15, 0.0);
        }
    }

    private void removeVisual(ExplosiveRuntime runtime) {
        World world = server.getWorld(runtime.getWorldId());
        if (world == null) return;

        Entity entity = world.getEntity(runtime.getVisualEntityId());
        if (entity != null) entity.remove();
    }
}