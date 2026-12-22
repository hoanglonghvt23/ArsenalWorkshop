package me.model.arsenalWorkshop.utility;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.hud.ProgressBar;
import me.model.arsenalWorkshop.item.ItemResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The utility items except the bags (see {@link ContainerItemService}): flashlight, range finder, flare and grappling hook. One timer (every 2 ticks) runs while the service exists
 * (it is created in enableGameplay and stopped by {@link #clear()}); it only does work for players that use an item.
 */
public final class UtilityService {
    public record Pos(UUID world, int x, int y, int z) {
        static Pos of(Block block) {
            return new Pos(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }

        Location location() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z);
        }
    }

    private record Flare(Pos pos, long expires, boolean light) {
    }

    private static final class Pull {
        final Vector target;
        int ticksLeft;

        Pull(Vector target, int ticksLeft) {
            this.target = target;
            this.ticksLeft = ticksLeft;
        }
    }

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver resolver;
    private final UtilitySettings settings;
    private final Set<UtilityItem> available = EnumSet.noneOf(UtilityItem.class);
    private final BlockData lightData;
    private final NamespacedKey flareKey;

    private final Set<UUID> lit = new HashSet<>();
    private final Map<UUID, List<Pos>> lights = new HashMap<>();
    private final Map<UUID, Set<UUID>> lightViewers = new HashMap<>();   // lit player -> who currently sees the light blocks
    private final List<Flare> flares = new ArrayList<>();
    private final Map<UUID, Long> finderCooldown = new HashMap<>();
    private final Map<UUID, Pull> pulls = new HashMap<>();
    private final Map<UUID, Long> grappleReady = new HashMap<>();
    private int inFlight;
    private int tick;
    private BukkitTask task;

    public UtilityService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver resolver, UtilitySettings settings) {
        this.plugin = plugin;
        this.schedulerManager = schedulerManager;
        this.resolver = resolver;
        this.settings = settings;
        Levelled level = (Levelled) Material.LIGHT.createBlockData();
        level.setLevel(15);
        this.lightData = level;
        this.flareKey = new NamespacedKey(plugin, "utility_flare");
        for (UtilityItem item : UtilityItem.values()) {
            if (resolver.exists(settings.items().get(item))) available.add(item);
            else plugin.getLogger().warning("Utility item '" + item.key + "' is off: " + settings.items().get(item) + " does not exist in ItemsAdder.");
        }
    }

    public void start() {
        if (task == null) task = schedulerManager.runTimer(this::tick, 2L, 2L);
    }

    public boolean has(UtilityItem kind) {
        return available.contains(kind);
    }

    public boolean is(ItemStack item, UtilityItem kind) {
        return item != null && !item.getType().isAir() && available.contains(kind) && resolver.matches(item, settings.items().get(kind));
    }

    // ---- flashlight ----

    public void toggleFlashlight(Player player) {
        UUID id = player.getUniqueId();
        if (lit.remove(id)) {
            clearLights(player.getUniqueId());
            player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.6f, 0.8f);
        } else {
            lit.add(id);
            player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.6f, 1.4f);
            updateFlashlight(player);
        }
    }

    private boolean holdsFlashlight(Player player) {
        return is(player.getInventory().getItemInMainHand(), UtilityItem.FLASHLIGHT) || is(player.getInventory().getItemInOffHand(), UtilityItem.FLASHLIGHT);
    }

    private void tickFlashlights() {
        for (UUID id : new ArrayList<>(lit)) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline() || !holdsFlashlight(player)) {
                lit.remove(id);
                clearLights(id);
                continue;
            }
            updateFlashlight(player);
        }
    }

    private void updateFlashlight(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        int range = settings.flashlightRange();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, direction, range, FluidCollisionMode.NEVER, true);
        List<Pos> next = new ArrayList<>();
        double distance = range;
        if (hit != null && hit.getHitBlock() != null && hit.getHitBlockFace() != null) {
            distance = eye.toVector().distance(hit.getHitPosition());
        }
        // The light block is only ever put in a block of air: a "passable" block such as water, thin snow or tall grass
        // would be replaced (and vanish) on the client while it is lit.
        Block end = airAlongRay(eye, direction, distance);
        if (end != null) next.add(Pos.of(end));
        Block middle = airAlongRay(eye, direction, distance * 0.45);
        if (middle != null && !middle.equals(end)) next.add(Pos.of(middle));

        UUID id = player.getUniqueId();
        List<Pos> old = lights.getOrDefault(id, List.of());
        Set<UUID> seen = lightViewers.getOrDefault(id, Set.of());

        // Who should see the light: everybody near (re-checked twice a second, so this stays cheap), the holder always.
        Set<UUID> want = seen;
        if (!lights.containsKey(id) || tick % 5 == 0) want = viewersOf(player);

        // Those who walked out of range get the real blocks back.
        for (UUID viewerId : seen) {
            if (want.contains(viewerId)) continue;
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null) for (Pos pos : old) restore(viewer, pos);
        }
        // Everybody else only receives what changed; a new viewer receives every light block once.
        if (!want.isEmpty() && (!next.equals(old) || !want.equals(seen))) {
            for (UUID viewerId : want) {
                Player viewer = Bukkit.getPlayer(viewerId);
                if (viewer == null) continue;
                boolean known = seen.contains(viewerId);
                if (known) for (Pos pos : old) if (!next.contains(pos)) restore(viewer, pos);
                for (Pos pos : next) {
                    if (known && old.contains(pos)) continue;
                    Location at = pos.location();
                    if (at != null) viewer.sendBlockChange(at, lightData);
                }
            }
        }
        lights.put(id, next);
        lightViewers.put(id, want);
    }

    /** The holder plus everyone within {@code flashlight.view_range} blocks in the same world. */
    private Set<UUID> viewersOf(Player holder) {
        Set<UUID> result = new HashSet<>();
        result.add(holder.getUniqueId());
        double range = settings.flashlightViewRange();
        if (range <= 0) return result;
        Location at = holder.getLocation();
        double limit = range * range;
        for (Player other : holder.getWorld().getPlayers()) {
            if (other != holder && other.getLocation().distanceSquared(at) <= limit) result.add(other.getUniqueId());
        }
        return result;
    }

    /** The nearest block of air at or just before {@code distance} along the ray, or null when there is none. */
    private static Block airAlongRay(Location eye, Vector direction, double distance) {
        for (int step = 0; step <= 4; step++) {
            double at = distance - step * 0.6;
            if (at < 1.0) break;
            Block block = eye.clone().add(direction.clone().multiply(at)).getBlock();
            if (block.getType().isAir()) return block;
        }
        return null;
    }

    private void clearLights(UUID id) {
        List<Pos> old = lights.remove(id);
        Set<UUID> viewers = lightViewers.remove(id);
        if (old == null || viewers == null) return;
        for (UUID viewerId : viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null) for (Pos pos : old) restore(viewer, pos);
        }
    }

    private void restore(Player player, Pos pos) {
        Location at = pos.location();
        if (at == null || !player.getWorld().getUID().equals(pos.world()) || !at.getWorld().isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) return;
        player.sendBlockChange(at, at.getBlock().getBlockData());
    }

    // ---- range finder ----

    public void measure(Player player) {
        long now = System.currentTimeMillis();
        Long until = finderCooldown.get(player.getUniqueId());
        if (until != null && until > now) return;
        finderCooldown.put(player.getUniqueId(), now + settings.rangeFinderCooldownTicks() * 50L);

        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTrace(eye, eye.getDirection(), settings.rangeFinderRange(), FluidCollisionMode.NEVER, true, 0.3,
                entity -> entity != player && !(entity instanceof Player other && other.getGameMode() == GameMode.SPECTATOR));
        if (hit == null) {
            player.sendActionBar(Component.text("§7Range finder: no target in range"));
            return;
        }
        double distance = eye.toVector().distance(hit.getHitPosition());
        Entity entity = hit.getHitEntity();
        String what = entity != null ? entity.getName() : "Terrain";
        player.sendActionBar(Component.text("§aRange finder: §f" + what + " §7- §e" + Math.round(distance) + " m"));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 1.6f);
    }

    // ---- flare ----

    /** @return an error for the player, or null when thrown */
    public String throwFlare(Player player) {
        if (flares.size() + inFlight >= settings.flareMaxActive()) return "Too many flares are burning right now.";
        ItemStack hand = player.getInventory().getItemInMainHand();
        ItemStack icon = hand.clone();
        icon.setAmount(1);
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else hand.setAmount(hand.getAmount() - 1);
        }
        Snowball ball = player.launchProjectile(Snowball.class, player.getEyeLocation().getDirection().multiply(settings.flareSpeed()));
        ball.setItem(icon);
        ball.getPersistentDataContainer().set(flareKey, PersistentDataType.BYTE, (byte) 1);
        inFlight++;
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8f, 0.7f);
        return null;
    }

    public void flareHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball ball) || !ball.getPersistentDataContainer().has(flareKey, PersistentDataType.BYTE)) return;
        inFlight = Math.max(0, inFlight - 1);
        Block at;
        if (event.getHitBlock() != null && event.getHitBlockFace() != null) at = event.getHitBlock().getRelative(event.getHitBlockFace());
        else at = ball.getLocation().getBlock();
        Block free = at;
        for (int i = 0; i < 3 && !free.getType().isAir(); i++) free = free.getRelative(BlockFace.UP);
        boolean light = free.getType().isAir();
        if (light) free.setBlockData(lightData, false);
        flares.add(new Flare(Pos.of(free), System.currentTimeMillis() + settings.flareSeconds() * 1000L, light));
        free.getWorld().playSound(free.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 0.6f);
        ball.remove();
    }

    private void tickFlares() {
        if (flares.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Flare flare : new ArrayList<>(flares)) {
            Location at = flare.pos().location();
            if (at == null) {
                flares.remove(flare);
                continue;
            }
            if (now >= flare.expires()) {
                removeLight(flare);
                flares.remove(flare);
                continue;
            }
            Location center = at.clone().add(0.5, 0.2, 0.5);
            World world = at.getWorld();
            world.spawnParticle(Particle.FLAME, center, 4, 0.08, 0.08, 0.08, 0.01);
            world.spawnParticle(Particle.DUST, center, 6, 0.15, 0.15, 0.15, 0, new Particle.DustOptions(Color.RED, 1.8f));
            world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, center.clone().add(0, 0.3, 0), 1, 0.05, 0.0, 0.05, 0.02);
        }
    }

    private void removeLight(Flare flare) {
        if (!flare.light()) return;
        Location at = flare.pos().location();
        if (at != null && at.getBlock().getType() == Material.LIGHT) at.getBlock().setType(Material.AIR, false);
    }

    // ---- grappling hook ----

    /** @return an error for the player, or null (also when the pull began) */
    public String useGrapple(Player player) {
        UUID id = player.getUniqueId();
        if (pulls.containsKey(id)) return null;
        if (player.isInsideVehicle()) return "You cannot use it while riding.";
        long now = System.currentTimeMillis();
        Long ready = grappleReady.get(id);
        if (ready != null && ready > now) return "Grappling hook is recharging (" + (ready - now + 999) / 1000 + " s).";

        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), settings.grappleRange(), FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null || hit.getHitBlockFace() == null) return "Nothing to hook onto within " + settings.grappleRange() + " blocks.";

        Vector target = hit.getHitPosition().add(hit.getHitBlockFace().getDirection().multiply(0.7)).subtract(new Vector(0, 0.5, 0));
        pulls.put(id, new Pull(target, settings.grappleMaxSeconds() * 10));
        grappleReady.put(id, now + settings.grappleCooldownSeconds() * 1000L);
        wearHook(player);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.0f, 0.6f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1.0f, 1.2f);
        return null;
    }

    /** One use of the hook's durability bar, if the item has one. */
    private void wearHook(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE) return;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!(hand.getItemMeta() instanceof Damageable damageable) || !damageable.hasMaxDamage()) return;
        damageable.setDamage(damageable.getDamage() + 1);
        if (damageable.getDamage() >= damageable.getMaxDamage()) {
            player.getInventory().setItemInMainHand(null);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
            player.sendMessage("§e[Grapple] §fYour grappling hook broke.");
        } else {
            hand.setItemMeta(damageable);
        }
    }

    private void tickPulls() {
        for (UUID id : new ArrayList<>(pulls.keySet())) {
            Player player = Bukkit.getPlayer(id);
            Pull pull = pulls.get(id);
            if (player == null || pull == null || !player.isOnline() || player.isDead() || player.isInsideVehicle()) {
                pulls.remove(id);
                continue;
            }
            Vector to = pull.target.clone().subtract(player.getLocation().toVector());
            pull.ticksLeft -= 2;
            if (to.lengthSquared() < 1.2 * 1.2 || pull.ticksLeft <= 0) {
                pulls.remove(id);
                player.setVelocity(player.getVelocity().multiply(0.4));
                continue;
            }
            // The rope: a short line of sparks from the hand to the hook point.
            Location from = player.getEyeLocation().subtract(0, 0.3, 0);
            Vector line = pull.target.clone().add(new Vector(0, 0.5, 0)).subtract(from.toVector());
            double length = line.length();
            if (length > 0.01) {
                Vector step = line.clone().normalize().multiply(Math.max(1.0, length / 12));
                Location at = from.clone();
                for (double walked = 0; walked < length; walked += step.length()) {
                    player.getWorld().spawnParticle(Particle.CRIT, at, 1, 0, 0, 0, 0);
                    at.add(step);
                }
            }
            player.setVelocity(to.normalize().multiply(settings.grappleSpeed()));
        }
    }

    // ---- lifecycle ----

    /** Quit and death: nothing of a player's utility state may stay behind. */
    public void release(Player player) {
        UUID id = player.getUniqueId();
        if (lit.remove(id)) clearLights(id);
        else lights.remove(id);
        finderCooldown.remove(id);
        pulls.remove(id);
    }

    public void clear() {
        for (Player player : Bukkit.getOnlinePlayers()) release(player);
        for (Flare flare : flares) removeLight(flare);
        flares.clear();
        lit.clear();
        lights.clear();
        lightViewers.clear();
        pulls.clear();
        grappleReady.clear();
        inFlight = 0;
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    // ---- timer ----

    private void tick() {
        tick++;
        tickFlashlights();
        tickPulls();
        if (tick % 2 == 0) tickFlares();
    }
}
