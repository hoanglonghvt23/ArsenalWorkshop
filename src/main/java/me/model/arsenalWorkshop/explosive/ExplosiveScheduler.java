package me.model.arsenalWorkshop.explosive;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.data.PersistentEffectRuntime;
import me.model.arsenalWorkshop.explosive.data.SmokeEffectRuntime;
import me.model.arsenalWorkshop.explosive.data.ZoneEffectRuntime;
import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;
import me.model.arsenalWorkshop.explosive.effect.ZoneEffectTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import me.model.arsenalWorkshop.explosive.processor.ExplosivePhysicsProcessor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public final class ExplosiveScheduler {
    private static final int SMOKE_SHRINK_TICKS = 40;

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
        for (PersistentEffectRuntime runtime : persistentEffectRegistry.values()) removeSmokeBody(runtime);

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
            else if (runtime instanceof ZoneEffectRuntime zoneRuntime) updateZone(world, zoneRuntime);
        }

        for (PersistentEffectRuntime runtime : persistentEffectRegistry.values()) {
            if (runtime.isExpired()) removeSmokeBody(runtime);
        }

        persistentEffectRegistry.removeExpired();
    }

    private void removeSmokeBody(PersistentEffectRuntime runtime) {
        if (!(runtime instanceof SmokeEffectRuntime smoke) || smoke.getBoxes().isEmpty()) return;

        World world = server.getWorld(runtime.getWorldId());
        if (world != null) {
            for (SmokeEffectRuntime.SmokeBox box : smoke.getBoxes()) {
                Entity entity = world.getEntity(box.entityId());
                if (entity != null) entity.remove();
            }
        }
        smoke.getBoxes().clear();
    }

    private void updateSmoke(World world, SmokeEffectRuntime runtime) {
        boolean render = runtime.advanceAndShouldRender(updateIntervalTicks);
        SmokeEffectTemplate template = runtime.getTemplate();

        if (template.isSolid()) updateSmokeBody(world, runtime);
        if (!render) return;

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

    /**
     * Opaque smoke body: a few block displays at different yaw angles form a round column. Each box is paired with
     * an inverted twin (negative scale) so it is opaque both from outside and from inside, which blocks sight in both
     * directions. The client animates growing and shrinking, so there is no per-tick server cost.
     */
    private void updateSmokeBody(World world, SmokeEffectRuntime runtime) {
        SmokeEffectTemplate template = runtime.getTemplate();

        if (!runtime.isSolidSpawned()) {
            runtime.setSolidSpawned(true);
            spawnSmokeBody(world, runtime, template);
            return;
        }

        if (!runtime.isShrinking() && runtime.getRemainingTicks() <= SMOKE_SHRINK_TICKS) {
            runtime.setShrinking(true);
            animateSmokeBody(world, runtime, 0.0f, Math.max(1, runtime.getRemainingTicks()));
        }
    }

    private void spawnSmokeBody(World world, SmokeEffectRuntime runtime, SmokeEffectTemplate template) {
        BlockData data = template.solidBlock().createBlockData();
        Location base = new Location(world, runtime.getX(), runtime.getY() + template.height() / 2.0, runtime.getZ());

        for (int layer = 0; layer < template.solidLayers(); layer++) {
            float yaw = (float) Math.toRadians(90.0 * layer / template.solidLayers());

            for (int twin = 0; twin < 2; twin++) {
                boolean inverted = twin == 1;
                BlockDisplay display = world.spawn(base, BlockDisplay.class, entity -> {
                    entity.setBlock(data);
                    entity.setPersistent(false);
                    entity.setBrightness(new Display.Brightness(15, 15));
                    entity.setShadowRadius(0.0f);
                    entity.setViewRange(2.0f);
                    entity.setTransformation(boxTransformation(template, yaw, inverted, 0.0f));
                });
                runtime.getBoxes().add(new SmokeEffectRuntime.SmokeBox(display.getUniqueId(), yaw, inverted));
            }
        }

        // A moment later the boxes animate from nothing to full size; the client interpolates the growth.
        int growTicks = Math.max(1, template.expandTicks());
        schedulerManager.runLater(() -> animateSmokeBody(world, runtime, 1.0f, growTicks), 2L);
    }

    private void animateSmokeBody(World world, SmokeEffectRuntime runtime, float factor, int ticks) {
        SmokeEffectTemplate template = runtime.getTemplate();

        for (SmokeEffectRuntime.SmokeBox box : runtime.getBoxes()) {
            if (!(world.getEntity(box.entityId()) instanceof BlockDisplay display)) continue;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ticks);
            display.setTransformation(boxTransformation(template, box.yaw(), box.inverted(), factor));
        }
    }

    /** Box of width 1.5 x radius and the template height, scaled by {@code factor}, centered on the entity position. */
    private Transformation boxTransformation(SmokeEffectTemplate template, float yaw, boolean inverted, float factor) {
        float f = Math.max(0.001f, factor);
        float side = (float) (template.radius() * 1.5) * f;
        float height = (float) template.height() * f;
        float sign = inverted ? -1.0f : 1.0f;

        Vector3f scale = new Vector3f(side * sign, height * sign, side * sign);
        Quaternionf rotation = new Quaternionf().rotationY(yaw);
        // Block displays are scaled from their corner, so shift by half the (rotated) size to keep the box centered.
        Vector3f translation = rotation.transform(new Vector3f(scale).mul(0.5f)).negate();

        return new Transformation(translation, rotation, scale, new Quaternionf());
    }

    private void updateZone(World world, ZoneEffectRuntime runtime) {
        if (!runtime.advanceAndShouldPulse(updateIntervalTicks)) return;

        ZoneEffectTemplate template = runtime.getTemplate();
        double radius = template.radius();
        double height = template.height();
        Location center = new Location(world, runtime.getX(), runtime.getY(), runtime.getZ());

        // A zone never forces chunks to load: it simply pauses while its area is unloaded.
        if (!world.isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4)) return;

        for (Entity entity : world.getNearbyEntities(center, radius, height, radius)) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (template.playersOnly() && !(living instanceof Player)) continue;

            double dx = living.getLocation().getX() - runtime.getX();
            double dz = living.getLocation().getZ() - runtime.getZ();
            if (dx * dx + dz * dz > radius * radius) continue;

            for (ZoneEffectTemplate.ZonePotion potion : template.potions()) {
                living.addPotionEffect(new PotionEffect(potion.type(), potion.durationTicks(), potion.amplifier(), true, true, true));
            }

            if (template.fireTicks() > 0) living.setFireTicks(Math.max(living.getFireTicks(), template.fireTicks()));
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        Color color = template.color();

        for (int i = 0; i < template.particleCount(); i++) {
            double angle = random.nextDouble(0.0, Math.PI * 2.0);
            double distance = Math.sqrt(random.nextDouble()) * radius;

            double x = runtime.getX() + Math.cos(angle) * distance;
            double y = runtime.getY() + random.nextDouble(0.0, height);
            double z = runtime.getZ() + Math.sin(angle) * distance;

            if (color != null) world.spawnParticle(template.particle(), x, y, z, 1, 0.0, 0.0, 0.0, 0.0, color);
            else world.spawnParticle(template.particle(), x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
        }
    }

    private void removeVisual(ExplosiveRuntime runtime) {
        World world = server.getWorld(runtime.getWorldId());
        if (world == null) return;

        Entity entity = world.getEntity(runtime.getVisualEntityId());
        if (entity != null) entity.remove();
    }
}