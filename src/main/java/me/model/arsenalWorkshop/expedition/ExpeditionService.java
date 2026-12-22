package me.model.arsenalWorkshop.expedition;

import io.papermc.paper.entity.TeleportFlag;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.hud.ProgressBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * The expedition radio. A happy ghast flies in, lands next to the caller, waits for riders, then flies up and
 * the riders are dropped over the other world with a slow fall effect (no fall damage until they land). The
 * trip back is the same, so one radio does both ways. Ferries and fallers only keep ids and numbers; one timer
 * runs only while at least one of them exists.
 */
public final class ExpeditionService {
    private enum Phase { APPROACH, WAITING, ASCEND }

    private static final class Ferry {
        final UUID ghast;
        final UUID caller;
        final String worldName;
        final boolean toFrontier;
        final double spotX, spotY, spotZ;
        Phase phase = Phase.APPROACH;
        int ticks;
        boolean empty;
        CompletableFuture<double[]> landing;

        Ferry(UUID ghast, UUID caller, String worldName, boolean toFrontier, double x, double y, double z) {
            this.ghast = ghast;
            this.caller = caller;
            this.worldName = worldName;
            this.toFrontier = toFrontier;
            this.spotX = x;
            this.spotY = y;
            this.spotZ = z;
        }
    }

    private static final int ASCEND_TICKS = 70;
    private static final int FADE_TICKS = 40;
    private static final int LANDING_TIMEOUT_TICKS = 160;
    private static final int LANDING_ATTEMPTS = 10;
    private static final int MIN_FALL_TICKS = 40;
    private static final int LANDED_GRACE_TICKS = 20;
    private static final int MAX_FALL_TICKS = 20 * 240;
    private static final Set<Material> BAD_GROUND = Set.of(Material.LAVA, Material.MAGMA_BLOCK, Material.CACTUS, Material.FIRE,
            Material.SOUL_FIRE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH);

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ExpeditionSettings settings;
    private final Executor mainThread;
    private final Random random = new Random();
    private final NamespacedKey originKey;
    private final NamespacedKey fallKey;

    private final Map<UUID, Ferry> ferries = new HashMap<>();          // ghast id -> ferry
    private final Map<UUID, int[]> fallers = new HashMap<>();          // player -> {age, ticks since landing or -1}
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> lastDamage = new HashMap<>();
    private boolean releasing;
    private BukkitTask task;

    public ExpeditionService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ExpeditionSettings settings) {
        this.plugin = plugin;
        this.schedulerManager = schedulerManager;
        this.settings = settings;
        this.mainThread = runnable -> schedulerManager.runSync(runnable);
        this.originKey = new NamespacedKey(plugin, "expedition_origin");
        this.fallKey = new NamespacedKey(plugin, "expedition_fall");
    }

    // ---- calling the ferry ----

    /** @return an error message for the player, or null when the ghast is on its way */
    public String call(Player player) {
        UUID id = player.getUniqueId();
        if (isCaller(id)) return "A ghast is already on its way to you.";
        if (player.isInsideVehicle()) return "Get off your vehicle first.";
        if (fallers.containsKey(id)) return "You are still falling.";

        Long until = cooldowns.get(id);
        if (until != null && until > System.currentTimeMillis()) {
            return "The radio is recharging (" + ((until - System.currentTimeMillis() + 999) / 1000) + "s).";
        }
        Long hurt = lastDamage.get(id);
        if (hurt != null && System.currentTimeMillis() - hurt < settings.combatSeconds() * 1000L) {
            return "You cannot call the ghast right after taking damage.";
        }

        World world = player.getWorld();
        boolean toFrontier;
        if (world.getName().equals(settings.homeWorld())) toFrontier = true;
        else if (world.getName().equals(settings.frontierWorld())) toFrontier = false;
        else return "The radio has no signal in this world.";
        World destination = Bukkit.getWorld(toFrontier ? settings.frontierWorld() : settings.homeWorld());
        if (destination == null) return "The destination is not available right now.";

        Location feet = player.getLocation();
        if (world.getHighestBlockYAt(feet) > feet.getBlockY()) return "You need open sky above you to call the ghast.";
        Location spot = findSpot(player);
        if (spot == null) return "Not enough open space. The ghast needs a clear area of about 6x6 blocks.";

        double angle = random.nextDouble() * Math.PI * 2;
        Location start = spot.clone().add(Math.cos(angle) * settings.approachDistance(), settings.approachHeight(),
                Math.sin(angle) * settings.approachDistance());
        start.setYaw(yawTo(spot.getX() - start.getX(), spot.getZ() - start.getZ()));
        start.setPitch(0f);
        HappyGhast ghast = spawnGhast(world, start);
        if (ghast == null) return "The ghast could not be spawned here.";

        Ferry ferry = new Ferry(ghast.getUniqueId(), id, world.getName(), toFrontier, spot.getX(), spot.getY(), spot.getZ());
        ferries.put(ghast.getUniqueId(), ferry);
        cooldowns.put(id, System.currentTimeMillis() + settings.cooldownSeconds() * 1000L);
        ensureTimer();
        world.playSound(feet, Sound.ENTITY_GHAST_AMBIENT, 1.0f, 0.8f);
        player.sendMessage("§a[Expedition] §fA ghast is coming to " + (toFrontier ? "take you to the frontier" : "take you home")
                + ". It waits §e" + settings.waitSeconds() + "s§f once it lands. Right click it to climb aboard.");
        return null;
    }

    /** Right click on a ferry ghast. @return true if the entity is a ferry (the click is consumed) */
    public boolean interact(Player player, Entity entity) {
        Ferry ferry = ferries.get(entity.getUniqueId());
        if (ferry == null) return false;
        if (ferry.phase != Phase.WAITING) {
            player.sendMessage("§e[Expedition] §fThe ghast is not ready for boarding yet.");
            return true;
        }
        if (player.isInsideVehicle()) return true;
        if (riders(entity).size() >= settings.maxRiders()) {
            player.sendMessage("§e[Expedition] §fThe ghast is full.");
            return true;
        }
        entity.addPassenger(player);
        return true;
    }

    public boolean isFerry(Entity entity) {
        return ferries.containsKey(entity.getUniqueId());
    }

    /** True while the ghast is flying away: its riders cannot get off. */
    public boolean holdsRiders(Entity vehicle) {
        Ferry ferry = ferries.get(vehicle.getUniqueId());
        return ferry != null && ferry.phase == Phase.ASCEND && !ferry.empty && !releasing;
    }

    public boolean isFalling(UUID player) {
        return fallers.containsKey(player);
    }

    public void noteDamage(UUID player) {
        lastDamage.put(player, System.currentTimeMillis());
    }

    // ---- players ----

    /** Join and enable: a player who was dropped and has not landed yet keeps the fall protection. */
    public void restore(Player player) {
        if (!player.getPersistentDataContainer().has(fallKey, PersistentDataType.BYTE)) return;
        beginFall(player);
    }

    /** Quit and death: the slow fall effect must not stay on the player. */
    public void release(Player player, boolean forget) {
        fallers.remove(player.getUniqueId());
        player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        if (forget) player.getPersistentDataContainer().remove(fallKey);
    }

    public void clear() {
        releasing = true;
        for (Ferry ferry : new ArrayList<>(ferries.values())) {
            Entity ghast = Bukkit.getEntity(ferry.ghast);
            if (ghast != null) {
                for (Entity rider : new ArrayList<>(ghast.getPassengers())) ghast.removePassenger(rider);
                ghast.remove();
            }
        }
        releasing = false;
        ferries.clear();
        for (UUID id : new HashSet<>(fallers.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        }
        fallers.clear();
        cooldowns.clear();
        lastDamage.clear();
        stopTimer();
    }

    // ---- timer ----

    private void ensureTimer() {
        if (task == null) task = schedulerManager.runTimer(this::tick, 1L, 1L);
    }

    private void stopTimer() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (Ferry ferry : new ArrayList<>(ferries.values())) tickFerry(ferry);
        tickFallers();
        if (ferries.isEmpty() && fallers.isEmpty()) stopTimer();
    }

    private void tickFerry(Ferry ferry) {
        Entity ghast = Bukkit.getEntity(ferry.ghast);
        if (ghast == null || !ghast.isValid()) {
            ferries.remove(ferry.ghast);
            return;
        }
        switch (ferry.phase) {
            case APPROACH -> tickApproach(ferry, ghast);
            case WAITING -> tickWaiting(ferry, ghast);
            case ASCEND -> tickAscend(ferry, ghast);
        }
    }

    private void tickApproach(Ferry ferry, Entity ghast) {
        Location now = ghast.getLocation();
        double dx = ferry.spotX - now.getX(), dy = ferry.spotY - now.getY(), dz = ferry.spotZ - now.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double step = Math.min(0.8, Math.max(0.12, distance * 0.07));
        if (distance <= step) {
            Location spot = now.clone();
            spot.setX(ferry.spotX);
            spot.setY(ferry.spotY);
            spot.setZ(ferry.spotZ);
            move(ghast, spot);
            ferry.phase = Phase.WAITING;
            ferry.ticks = 0;
            Player caller = Bukkit.getPlayer(ferry.caller);
            if (caller != null) caller.sendMessage("§a[Expedition] §fThe ghast has landed. Right click it to climb aboard.");
            return;
        }
        Location next = now.clone().add(dx / distance * step, dy / distance * step, dz / distance * step);
        next.setYaw(yawTo(dx, dz));
        move(ghast, next);
    }

    private void tickWaiting(Ferry ferry, Entity ghast) {
        ferry.ticks++;
        int waitTicks = settings.waitSeconds() * 20;
        List<Player> riders = riders(ghast);
        if (riders.size() >= settings.maxRiders() && ferry.ticks < waitTicks - 40) ferry.ticks = Math.max(ferry.ticks, waitTicks - 40);

        if (ferry.ticks % 10 == 0) {
            ghast.getWorld().spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, ferry.spotX, ferry.spotY + 0.5, ferry.spotZ, 6, 0.4, 0.1, 0.4, 0.02);
        }
        if (ferry.ticks % 5 == 0) {
            Component bar = ProgressBar.line("Departure", Math.min(1.0, ferry.ticks / (double) waitTicks));
            Player caller = Bukkit.getPlayer(ferry.caller);
            if (caller != null && !riders.contains(caller)) caller.sendActionBar(bar);
            for (Player rider : riders) rider.sendActionBar(bar);
        }
        if (ferry.ticks >= waitTicks) depart(ferry, ghast, riders);
    }

    private void depart(Ferry ferry, Entity ghast, List<Player> riders) {
        ferry.phase = Phase.ASCEND;
        ferry.ticks = 0;
        Player caller = Bukkit.getPlayer(ferry.caller);
        if (riders.isEmpty()) {
            ferry.empty = true;
            cooldowns.remove(ferry.caller);
            if (caller != null) caller.sendMessage("§e[Expedition] §fNobody boarded, the ghast left.");
            return;
        }
        World destination = Bukkit.getWorld(ferry.toFrontier ? settings.frontierWorld() : settings.homeWorld());
        if (destination == null) {
            ferry.empty = true;
            for (Player rider : riders) rider.sendMessage("§c[Expedition] The destination is not available, the trip is cancelled.");
            releasing = true;
            for (Player rider : riders) ghast.removePassenger(rider);
            releasing = false;
            cooldowns.remove(ferry.caller);
            return;
        }
        int centerX, centerZ, radius;
        if (ferry.toFrontier) {
            centerX = settings.frontierCenterX();
            centerZ = settings.frontierCenterZ();
            radius = settings.frontierRadius();
            for (Player rider : riders) rememberOrigin(rider);
        } else {
            int[] origin = caller == null ? null : readOrigin(caller);
            Location spawn = destination.getSpawnLocation();
            centerX = origin != null ? origin[0] : spawn.getBlockX();
            centerZ = origin != null ? origin[1] : spawn.getBlockZ();
            radius = settings.homeRadius();
        }
        ferry.landing = findLanding(destination, centerX, centerZ, radius, LANDING_ATTEMPTS);
        for (Player rider : riders) rider.sendMessage("§a[Expedition] §fHold on, you will be dropped from the sky. You will not take fall damage.");
        ghast.getWorld().playSound(ghast.getLocation(), Sound.ENTITY_GHAST_SCREAM, 1.2f, 0.7f);
    }

    private void tickAscend(Ferry ferry, Entity ghast) {
        ferry.ticks++;
        Location now = ghast.getLocation();
        double ceiling = ghast.getWorld().getMaxHeight() - 6;
        double rise = Math.min(2.0, 0.15 + ferry.ticks * 0.04);
        if (now.getY() + rise < ceiling) {
            Location next = now.clone().add(0, rise, 0);
            move(ghast, next);
        }
        if (ferry.empty) {
            if (ferry.ticks >= 50) removeFerry(ferry, ghast);
            return;
        }
        if (ferry.ticks == ASCEND_TICKS - FADE_TICKS) {
            for (Player rider : riders(ghast)) {
                rider.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, FADE_TICKS + 30, 0, false, false, false));
            }
        }
        boolean landingReady = ferry.landing != null && ferry.landing.isDone();
        if (ferry.ticks >= ASCEND_TICKS && (landingReady || ferry.ticks >= ASCEND_TICKS + LANDING_TIMEOUT_TICKS)) finish(ferry, ghast, landingReady);
    }

    private void finish(Ferry ferry, Entity ghast, boolean landingReady) {
        World destination = Bukkit.getWorld(ferry.toFrontier ? settings.frontierWorld() : settings.homeWorld());
        List<Player> riders = riders(ghast);
        double[] landing = landingReady ? ferry.landing.getNow(null) : null;
        if (landing == null && destination != null) {
            Location spawn = destination.getSpawnLocation();
            landing = new double[]{spawn.getX(), spawn.getZ(), destination.getHighestBlockYAt(spawn) + 1};
        }
        // Protect first: whatever happens to the teleport the rider is already safe from the fall.
        for (Player rider : riders) beginFall(rider);
        releasing = true;
        for (Player rider : riders) ghast.removePassenger(rider);
        releasing = false;
        removeFerry(ferry, ghast);
        if (destination == null || landing == null) return;

        double groundY = landing[2];
        double dropY = Math.min(destination.getMaxHeight() - 2, groundY + settings.dropHeight());
        for (Player rider : riders) {
            Location target = new Location(destination, landing[0] + (random.nextDouble() - 0.5) * 6, dropY,
                    landing[1] + (random.nextDouble() - 0.5) * 6, rider.getLocation().getYaw(), 0f);
            rider.teleportAsync(target).thenAccept(done -> {
                rider.removePotionEffect(PotionEffectType.BLINDNESS);
                if (done) {
                    rider.sendMessage("§a[Expedition] §fJump! You fall slowly until you touch down.");
                    rider.playSound(rider.getLocation(), Sound.ITEM_ELYTRA_FLYING, 0.8f, 1.0f);
                }
            });
        }
    }

    private void removeFerry(Ferry ferry, Entity ghast) {
        ferries.remove(ferry.ghast);
        ghast.remove();
    }

    // ---- falling ----

    private void beginFall(Player player) {
        fallers.put(player.getUniqueId(), new int[]{0, -1});
        player.getPersistentDataContainer().set(fallKey, PersistentDataType.BYTE, (byte) 1);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        ensureTimer();
    }

    private void tickFallers() {
        for (UUID id : new ArrayList<>(fallers.keySet())) {
            Player player = Bukkit.getPlayer(id);
            int[] state = fallers.get(id);
            if (player == null) {
                fallers.remove(id);
                continue;
            }
            state[0]++;
            boolean down = state[0] >= MIN_FALL_TICKS && (player.isOnGround() || player.isInWater() || player.isInsideVehicle());
            if (state[1] < 0 && down) state[1] = 0;
            if (state[1] >= 0) state[1]++;
            if (state[1] >= LANDED_GRACE_TICKS || state[0] >= MAX_FALL_TICKS) {
                release(player, true);
            }
        }
    }

    // ---- helpers ----

    private HappyGhast spawnGhast(World world, Location at) {
        try {
            return world.spawn(at, HappyGhast.class, ghast -> {
                ghast.setAI(false);
                ghast.setInvulnerable(true);
                ghast.setPersistent(false);
                ghast.setRemoveWhenFarAway(false);
                ghast.setCollidable(false);
                ghast.setGravity(false);
                ghast.getEquipment().setItem(EquipmentSlot.BODY, new ItemStack(Material.WHITE_HARNESS));
            });
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not spawn the expedition ghast: " + exception.getMessage());
            return null;
        }
    }

    private void move(Entity ghast, Location to) {
        ghast.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
    }

    private List<Player> riders(Entity ghast) {
        List<Player> players = new ArrayList<>();
        for (Entity passenger : ghast.getPassengers()) if (passenger instanceof Player player) players.add(player);
        return players;
    }

    private boolean isCaller(UUID id) {
        for (Ferry ferry : ferries.values()) if (ferry.caller.equals(id)) return true;
        return false;
    }

    private static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** A clear place in front of the player for the 4x4x4 ghast: a spot on the ground with open air above it. */
    private Location findSpot(Player player) {
        World world = player.getWorld();
        Location feet = player.getLocation();
        double facing = Math.toRadians(feet.getYaw());
        for (int turn = 0; turn < 4; turn++) {
            double angle = facing + turn * Math.PI / 2;
            int x = feet.getBlockX() + (int) Math.round(-Math.sin(angle) * 5);
            int z = feet.getBlockZ() + (int) Math.round(Math.cos(angle) * 5);
            int y = feet.getBlockY();
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            int ground = world.getHighestBlockYAt(x, z) + 1;
            if (Math.abs(ground - y) > 2) continue;
            if (isClear(world, x, ground, z)) return new Location(world, x + 0.5, ground, z + 0.5);
        }
        return null;
    }

    private boolean isClear(World world, int cx, int groundY, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    Block block = world.getBlockAt(cx + dx, groundY + dy, cz + dz);
                    if (!block.isPassable() || block.isLiquid()) return false;
                }
            }
        }
        return true;
    }

    private CompletableFuture<double[]> findLanding(World world, int centerX, int centerZ, int radius, int attempts) {
        CompletableFuture<double[]> result = new CompletableFuture<>();
        tryLanding(world, centerX, centerZ, radius, attempts, result);
        return result;
    }

    private void tryLanding(World world, int centerX, int centerZ, int radius, int left, CompletableFuture<double[]> result) {
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = radius * Math.sqrt(random.nextDouble());
        int x = centerX + (int) Math.round(Math.cos(angle) * distance);
        int z = centerZ + (int) Math.round(Math.sin(angle) * distance);
        world.getChunkAtAsync(x >> 4, z >> 4).thenAcceptAsync(chunk -> {
            int y = world.getHighestBlockYAt(x, z);
            Block ground = world.getBlockAt(x, y, z);
            boolean safe = !ground.isLiquid() && !BAD_GROUND.contains(ground.getType())
                    && world.getWorldBorder().isInside(new Location(world, x, y, z));
            if (safe || left <= 1) result.complete(new double[]{x + 0.5, z + 0.5, y + 1});
            else tryLanding(world, centerX, centerZ, radius, left - 1, result);
        }, mainThread);
    }

    private void rememberOrigin(Player player) {
        Location at = player.getLocation();
        player.getPersistentDataContainer().set(originKey, PersistentDataType.STRING, at.getWorld().getName() + ";" + at.getBlockX() + ";" + at.getBlockZ());
    }

    private int[] readOrigin(Player player) {
        String raw = player.getPersistentDataContainer().get(originKey, PersistentDataType.STRING);
        if (raw == null) return null;
        String[] parts = raw.split(";");
        if (parts.length != 3 || !parts[0].equals(settings.homeWorld())) return null;
        try {
            return new int[]{Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
