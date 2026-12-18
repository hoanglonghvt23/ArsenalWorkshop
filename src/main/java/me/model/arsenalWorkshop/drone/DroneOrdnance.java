package me.model.arsenalWorkshop.drone;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What drones leave behind: falling bombs and planted mines. Nothing is persistent; one timer runs while any exist. */
final class DroneOrdnance {
    private static final int MINE_ARM_TICKS = 60;
    private static final int MINES_PER_PLAYER = 3;
    private static final double GRAVITY = 0.04;
    private static final double MAX_FALL = 1.5;

    private static final class Bomb {
        private ItemDisplay display;
        private Location at;
        private double speed;
        private ExplosiveTemplate template;
        private UUID owner;
    }

    private static final class Mine {
        private Location at;
        private ExplosiveTemplate template;
        private UUID owner;
        private double radius;
        private int lifetime;
        private int age;
    }

    private final SchedulerManager schedulerManager;
    private final ExplosiveDetonationProcessor detonationProcessor;
    private final List<Bomb> bombs = new ArrayList<>();
    private final List<Mine> mines = new ArrayList<>();
    private BukkitTask task;

    DroneOrdnance(SchedulerManager schedulerManager, ExplosiveDetonationProcessor detonationProcessor) {
        this.schedulerManager = schedulerManager;
        this.detonationProcessor = detonationProcessor;
    }

    void drop(Location from, ItemStack model, ExplosiveTemplate template, UUID owner) {
        Bomb bomb = new Bomb();
        bomb.at = new Location(from.getWorld(), from.getX(), from.getY(), from.getZ());
        bomb.template = template;
        bomb.owner = owner;
        bomb.display = from.getWorld().spawn(bomb.at, ItemDisplay.class, display -> {
            display.setItemStack(model);
            display.setPersistent(false);
            display.setTeleportDuration(1);
        });
        bombs.add(bomb);
        from.getWorld().playSound(from, Sound.ENTITY_ARROW_SHOOT, 1.0f, 0.5f);
        ensureTimer();
    }

    boolean canPlant(UUID owner) {
        return mines.stream().filter(mine -> mine.owner.equals(owner)).count() < MINES_PER_PLAYER;
    }

    void plant(Location at, ExplosiveTemplate template, UUID owner, double radius, int lifetimeTicks) {
        Mine mine = new Mine();
        mine.at = at.clone();
        mine.template = template;
        mine.owner = owner;
        mine.radius = radius;
        mine.lifetime = lifetimeTicks;
        mines.add(mine);
        ensureTimer();
    }

    void clear() {
        bombs.forEach(bomb -> bomb.display.remove());
        bombs.clear();
        mines.clear();
        stopIfIdle();
    }

    private void tick() {
        // Detonations run after both loops: an explosion may end a flight or hurt whatever is being iterated.
        List<Runnable> blasts = new ArrayList<>();

        bombs.removeIf(bomb -> {
            bomb.speed = Math.min(MAX_FALL, bomb.speed + GRAVITY);
            World world = bomb.at.getWorld();
            if (!world.isChunkLoaded(bomb.at.getBlockX() >> 4, bomb.at.getBlockZ() >> 4)
                    || bomb.at.getY() < world.getMinHeight()) {
                bomb.display.remove();
                return true;
            }
            RayTraceResult hit = world.rayTraceBlocks(bomb.at, new Vector(0, -1, 0), bomb.speed, FluidCollisionMode.ALWAYS, true);
            if (hit == null) {
                bomb.at.subtract(0.0, bomb.speed, 0.0);
                bomb.display.teleport(bomb.at);
                return false;
            }
            Location impact = hit.getHitPosition().toLocation(world).add(0.0, 0.2, 0.0);
            bomb.display.remove();
            blasts.add(() -> detonationProcessor.detonateAt(bomb.template, impact, bomb.owner));
            return true;
        });

        mines.removeIf(mine -> {
            if (++mine.age > mine.lifetime) return true;
            World world = mine.at.getWorld();
            if (!world.isChunkLoaded(mine.at.getBlockX() >> 4, mine.at.getBlockZ() >> 4)) return false;
            // A faint trace, so a careful player can spot it.
            if (mine.age % 40 == 0) world.spawnParticle(Particle.SMOKE, mine.at.clone().add(0.0, 0.2, 0.0), 2, 0.1, 0.05, 0.1, 0.0);
            if (mine.age < MINE_ARM_TICKS || mine.age % 4 != 0) return false;
            if (world.getNearbyEntities(mine.at, mine.radius, mine.radius, mine.radius, DroneOrdnance::triggers).isEmpty()) return false;
            blasts.add(() -> detonationProcessor.detonateAt(mine.template, mine.at.clone().add(0.0, 0.2, 0.0), mine.owner));
            return true;
        });

        blasts.forEach(Runnable::run);
        stopIfIdle();
    }

    private static boolean triggers(Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof ArmorStand) return false;
        return !(entity instanceof Player player) || player.getGameMode() != GameMode.SPECTATOR;
    }

    private void ensureTimer() {
        if (task == null) task = schedulerManager.runTimer(this::tick, 1L, 1L);
    }

    private void stopIfIdle() {
        if (task != null && bombs.isEmpty() && mines.isEmpty()) {
            task.cancel();
            task = null;
        }
    }
}
