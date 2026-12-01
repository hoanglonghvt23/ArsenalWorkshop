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
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ExplosiveScheduler {
    private static final int SMOKE_SHRINK_TICKS = 40;
    private static final int SMOKE_CELLS_PER_TICK = 150;
    private static final double SMOKE_CENTER_LIFT = 1.0;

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
            double x;
            double y;
            double z;

            // Uniform random point inside the sphere (rejection sampling).
            do {
                x = random.nextDouble(-1.0, 1.0);
                y = random.nextDouble(-1.0, 1.0);
                z = random.nextDouble(-1.0, 1.0);
            } while (x * x + y * y + z * z > 1.0);

            world.spawnParticle(template.particle(), runtime.getX() + x * radius, smokeCenterY(runtime) + y * radius, runtime.getZ() + z * radius, 1, 0.15, 0.15, 0.15, 0.0);
        }
    }

    /**
     * Opaque smoke body: one item display per block cell inside the smoke sphere, each exactly one block in size,
     * so a cell is a solid cube both from outside and from inside (a neighbouring cube's outer face always faces the
     * viewer). Cells are spawned in batches ordered from the centre outwards, which also makes the cloud expand. The
     * client animates growing and shrinking, so there is no per-tick server cost.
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
        List<int[]> cells = collectSmokeCells(world, runtime, template);
        int growTicks = Math.max(2, template.expandTicks() / 4);

        for (int start = 0, batch = 0; start < cells.size(); start += SMOKE_CELLS_PER_TICK, batch++) {
            List<int[]> slice = cells.subList(start, Math.min(cells.size(), start + SMOKE_CELLS_PER_TICK));
            int delay = template.expandTicks() <= 0 ? 0 : (int) ((long) batch * template.expandTicks() / Math.max(1, cells.size() / SMOKE_CELLS_PER_TICK + 1));

            schedulerManager.runLater(() -> spawnSmokeBatch(world, runtime, template, slice, growTicks), delay);
        }
    }

    private void spawnSmokeBatch(World world, SmokeEffectRuntime runtime, SmokeEffectTemplate template, List<int[]> cells, int growTicks) {
        if (runtime.isExpired() || runtime.isShrinking()) return;

        ItemStack item = new ItemStack(template.solidBlock());
        List<ItemDisplay> spawned = new ArrayList<>(cells.size());

        for (int[] cell : cells) {
            Location center = new Location(world, cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5);

            ItemDisplay display = world.spawn(center, ItemDisplay.class, entity -> {
                entity.setItemStack(item);
                entity.setPersistent(false);
                entity.setBrightness(new Display.Brightness(15, 15));
                entity.setShadowRadius(0.0f);
                entity.setViewRange(2.0f);
                entity.setTransformation(cellTransformation(0.0f));
            });

            runtime.getBoxes().add(new SmokeEffectRuntime.SmokeBox(display.getUniqueId()));
            spawned.add(display);
        }

        // A moment later the cells animate from nothing to a full block; the client interpolates the growth.
        List<UUID> ids = spawned.stream().map(Entity::getUniqueId).toList();
        schedulerManager.runLater(() -> {
            if (runtime.isExpired() || runtime.isShrinking()) return;

            for (UUID id : ids) {
                if (!(world.getEntity(id) instanceof ItemDisplay display)) continue;
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(growTicks);
                display.setTransformation(cellTransformation(1.0f));
            }
        }, 2L);
    }

    /** The smoke is a sphere resting on the ground: its centre is a little above the grenade's position. */
    private double smokeCenterY(SmokeEffectRuntime runtime) {
        return runtime.getY() + SMOKE_CENTER_LIFT;
    }

    /** Free (non-solid) block cells inside the smoke sphere, nearest to the centre first, capped by max_cells. */
    private List<int[]> collectSmokeCells(World world, SmokeEffectRuntime runtime, SmokeEffectTemplate template) {
        double radius = template.radius();
        int cx = (int) Math.floor(runtime.getX());
        int cz = (int) Math.floor(runtime.getZ());
        double centerY = smokeCenterY(runtime);
        int cy = (int) Math.floor(centerY);
        int reach = (int) Math.ceil(radius);

        double innerRadius = Math.max(0.0, radius - 1.0);
        double innerRadiusSquared = innerRadius * innerRadius;
        ThreadLocalRandom random = ThreadLocalRandom.current();

        List<int[]> cells = new ArrayList<>();

        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double ox = cx + dx + 0.5 - runtime.getX();
                double oz = cz + dz + 0.5 - runtime.getZ();
                if (ox * ox + oz * oz > radius * radius) continue;

                int x = cx + dx;
                int z = cz + dz;

                // Never force chunks to load: unloaded columns are simply skipped.
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

                for (int dy = -reach; dy <= reach; dy++) {
                    int y = cy + dy;
                    double oy = y + 0.5 - centerY;
                    if (ox * ox + oy * oy + oz * oz > radius * radius) continue;
                    if (y < world.getMinHeight() || y >= world.getMaxHeight()) continue;
                    if (!world.getBlockAt(x, y, z).isPassable()) continue;

                    // Deep inside the sphere (every neighbouring cell is also inside) some cells are left out:
                    // the outer shell stays complete, so sight is still blocked, but there are fewer entities.
                    if (ox * ox + oy * oy + oz * oz <= innerRadiusSquared && random.nextDouble() < template.interiorSkip()) continue;

                    cells.add(new int[]{x, y, z});
                }
            }
        }

        double cxx = runtime.getX();
        double czz = runtime.getZ();

        cells.sort(Comparator.comparingDouble(c -> {
            double ddx = c[0] + 0.5 - cxx;
            double ddy = c[1] + 0.5 - centerY;
            double ddz = c[2] + 0.5 - czz;
            return ddx * ddx + ddy * ddy + ddz * ddz;
        }));

        return cells.size() > template.maxCells() ? new ArrayList<>(cells.subList(0, template.maxCells())) : cells;
    }

    private void animateSmokeBody(World world, SmokeEffectRuntime runtime, float factor, int ticks) {
        for (SmokeEffectRuntime.SmokeBox box : runtime.getBoxes()) {
            if (!(world.getEntity(box.entityId()) instanceof ItemDisplay display)) continue;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ticks);
            display.setTransformation(cellTransformation(factor));
        }
    }

    /** A cube of {@code factor} blocks (1 = exactly one block), centered on the entity position. */
    private Transformation cellTransformation(float factor) {
        float size = Math.max(0.001f, factor);

        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size, size, size), new Quaternionf());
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