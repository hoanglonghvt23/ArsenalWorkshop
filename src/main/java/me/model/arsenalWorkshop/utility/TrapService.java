package me.model.arsenalWorkshop.utility;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.processor.ExplosiveDetonationProcessor;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.medical.MedicalService;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.vehicle.BuildProtection;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bear traps and land mines: an item placed on the ground that waits for someone to step on it. A trap is a persistent
 * {@link ItemDisplay} (state in its PDC), so it survives restarts; the service only keeps a registry of the loaded ones.
 * One timer (every 4 ticks) exists for the service's lifetime and is stopped by {@link #clear()}.
 *
 * <p>Both traps are visible to everybody and anyone can take one up again (which also frees a bear trap's victim). A
 * mine is never placed on land its owner may not build on.
 */
public final class TrapService {
    private enum Type {
        BEAR_TRAP("bear_trap", UtilityItem.BEAR_TRAP),
        LAND_MINE("land_mine", UtilityItem.LAND_MINE);

        final String key;
        final UtilityItem item;

        Type(String key, UtilityItem item) {
            this.key = key;
            this.item = item;
        }

        static Type of(String key) {
            for (Type type : values()) if (type.key.equals(key)) return type;
            return null;
        }
    }

    private static final class Trap {
        final UUID id;
        final Type type;
        final UUID owner;
        final long armedAt;
        boolean closed;

        Trap(UUID id, Type type, UUID owner, long armedAt, boolean closed) {
            this.id = id;
            this.type = type;
            this.owner = owner;
            this.armedAt = armedAt;
            this.closed = closed;
        }
    }

    private record Caught(long until, UUID trapId) {
    }

    private static final double PICKUP_REACH = 4.0;

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver resolver;
    private final UtilityService utility;
    private final UtilitySettings settings;
    private final ExplosiveRegistry explosives;
    private final ExplosiveDetonationProcessor detonation;
    private final MedicalService medical;

    private final NamespacedKey typeKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey armedKey;
    private final NamespacedKey closedKey;
    private final NamespacedKey holdKey;

    private final Map<UUID, Trap> traps = new HashMap<>();
    private final Map<UUID, Caught> caught = new HashMap<>();
    private BukkitTask task;

    public TrapService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver resolver, UtilityService utility,
                       UtilitySettings settings, ExplosiveRegistry explosives, ExplosiveDetonationProcessor detonation, MedicalService medical) {
        this.plugin = plugin;
        this.schedulerManager = schedulerManager;
        this.resolver = resolver;
        this.utility = utility;
        this.settings = settings;
        this.explosives = explosives;
        this.detonation = detonation;
        this.medical = medical;
        this.typeKey = new NamespacedKey(plugin, "trap_type");
        this.ownerKey = new NamespacedKey(plugin, "trap_owner");
        this.armedKey = new NamespacedKey(plugin, "trap_armed_at");
        this.closedKey = new NamespacedKey(plugin, "trap_closed");
        this.holdKey = new NamespacedKey(plugin, "trap_hold");
    }

    public void start() {
        if (!explosives.contains(settings.mineExplosive())) {
            plugin.getLogger().warning("Land mines cannot explode: explosive '" + settings.mineExplosive() + "' does not exist in explosive/explosive.yml.");
        }
        for (World world : Bukkit.getWorlds()) track(world.getEntitiesByClass(ItemDisplay.class));
        if (task == null) task = schedulerManager.runTimer(this::tick, 4L, 4L);
    }

    /** True for the placeable trap items; the listener uses it to route a click. */
    public boolean isTrapItem(ItemStack item) {
        return typeOf(item) != null;
    }

    private Type typeOf(ItemStack item) {
        for (Type type : Type.values()) if (utility.is(item, type.item)) return type;
        return null;
    }

    // ---- loading ----

    public void track(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (!(entity instanceof ItemDisplay display)) continue;
            PersistentDataContainer data = display.getPersistentDataContainer();
            Type type = Type.of(data.get(typeKey, PersistentDataType.STRING));
            String owner = data.get(ownerKey, PersistentDataType.STRING);
            if (type == null || owner == null) continue;
            try {
                long armedAt = data.getOrDefault(armedKey, PersistentDataType.LONG, 0L);
                boolean closed = data.has(closedKey, PersistentDataType.BYTE);
                traps.put(display.getUniqueId(), new Trap(display.getUniqueId(), type, UUID.fromString(owner), armedAt, closed));
                display.setVisibleByDefault(true); // mines used to be hidden: show old ones too
            } catch (IllegalArgumentException ignored) {
                // a damaged owner id: leave the entity alone
            }
        }
    }

    public void untrack(Collection<? extends Entity> entities) {
        for (Entity entity : entities) traps.remove(entity.getUniqueId());
    }

    // ---- placing ----

    /** @return an error for the player, or null when the trap was placed */
    public String place(Player player, Block clicked, BlockFace face, ItemStack hand) {
        Type type = typeOf(hand);
        if (type == null) return null;
        if (face != BlockFace.UP) return "Place it on the ground.";
        Block above = clicked.getRelative(BlockFace.UP);
        if (!above.isPassable() || above.isLiquid()) return "There is no room for it here.";
        if (type == Type.LAND_MINE && !explosives.contains(settings.mineExplosive())) return "Land mines are not available right now.";

        int own = 0;
        for (Trap trap : traps.values()) if (trap.owner.equals(player.getUniqueId())) own++;
        if (own >= settings.trapMaxPerPlayer()) return "You can only have " + settings.trapMaxPerPlayer() + " traps set at once.";

        Location spot = above.getLocation().add(0.5, type == Type.BEAR_TRAP ? 0.06 : 0.03, 0.5);
        for (Trap trap : traps.values()) {
            Entity other = Bukkit.getEntity(trap.id);
            if (other != null && other.getWorld().equals(spot.getWorld()) && other.getLocation().distanceSquared(spot) < 1.0) return "There is already a trap here.";
        }
        if (type == Type.LAND_MINE && !BuildProtection.canBuild(player, above.getLocation())) return "You cannot set a mine on land you are not allowed to build on.";

        ItemStack icon = hand.clone();
        icon.setAmount(1);
        if (type == Type.LAND_MINE) {
            ItemStack camouflage = camouflage(clicked);
            if (camouflage != null) icon = camouflage;
        }
        final ItemStack shown = icon;
        if (player.getGameMode() != GameMode.CREATIVE) {
            if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else hand.setAmount(hand.getAmount() - 1);
        }

        long armedAt = System.currentTimeMillis() + settings.trapArmSeconds() * 1000L;
        spot.setYaw(ThreadLocalRandom.current().nextFloat() * 360f);
        ItemDisplay display = spot.getWorld().spawn(spot, ItemDisplay.class, d -> {
            d.setItemStack(shown);
            d.setPersistent(true);
            d.setViewRange(0.4f);
            if (type == Type.BEAR_TRAP) {
                // The bear trap is a 3D model that already lies flat: show it with the model's own "ground" display.
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
            } else {
                // The mine is a flat sprite: lay it down on the ground.
                d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) -Math.PI / 2, 1, 0, 0), new Vector3f(0.7f, 0.7f, 0.7f), new AxisAngle4f()));
            }
            PersistentDataContainer data = d.getPersistentDataContainer();
            data.set(typeKey, PersistentDataType.STRING, type.key);
            data.set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            data.set(armedKey, PersistentDataType.LONG, armedAt);
        });
        traps.put(display.getUniqueId(), new Trap(display.getUniqueId(), type, player.getUniqueId(), armedAt, false));

        player.getWorld().playSound(spot, type == Type.LAND_MINE ? Sound.BLOCK_STONE_PLACE : Sound.BLOCK_CHAIN_PLACE, 1.0f, 0.8f);
        player.sendMessage("§a[Trap] §fSet. It arms in " + settings.trapArmSeconds() + " s. Sneak + right click it to take it back.");
        return null;
    }

    // ---- camouflage ----

    /**
     * The mine is drawn with the ItemsAdder item {@code <land mine id>_<variant>} that matches the ground it lies on
     * (grass, sand, stone, snow, nether); a missing variant falls back to the normal item.
     */
    private ItemStack camouflage(Block ground) {
        String id = settings.items().get(UtilityItem.LAND_MINE) + "_" + variantOf(ground.getType());
        return resolver.exists(id) ? resolver.create(id, 1) : null;
    }

    private static String variantOf(Material material) {
        String name = material.name();
        if (name.contains("SNOW") || name.contains("ICE")) return "snow";
        if (name.contains("SAND") || name.contains("TERRACOTTA")) return "sand";
        if (name.contains("NETHER") || name.contains("SOUL") || name.contains("BASALT") || name.contains("BLACKSTONE")
                || name.contains("CRIMSON") || name.contains("WARPED") || name.contains("MAGMA")) return "nether";
        if (name.contains("GRASS") || name.contains("DIRT") || name.contains("PODZOL") || name.contains("MYCELIUM")
                || name.contains("MOSS") || name.contains("MUD") || name.contains("FARMLAND")) return "grass";
        return "stone";
    }

    // ---- taking up ----

    /** Sneak + right click on a trap you are looking at. @return true when a trap was picked up */
    public boolean tryPickup(Player player) {
        Location eye = player.getEyeLocation();
        Vector origin = eye.toVector();
        Vector direction = eye.getDirection();
        Trap best = null;
        Entity bestEntity = null;
        double bestDistance = Double.MAX_VALUE;
        for (Trap trap : traps.values()) {
            Entity entity = Bukkit.getEntity(trap.id);
            if (entity == null || !entity.getWorld().equals(player.getWorld())) continue;
            Vector toTrap = entity.getLocation().toVector().subtract(origin);
            double along = toTrap.dot(direction);
            if (along < 0 || along > PICKUP_REACH) continue;
            double off = toTrap.clone().subtract(direction.clone().multiply(along)).length();
            if (off > 0.8 || along >= bestDistance) continue;
            best = trap;
            bestEntity = entity;
            bestDistance = along;
        }
        if (best == null) return false;

        ItemStack back = resolver.create(settings.items().get(best.type.item), 1);
        remove(best, bestEntity);
        if (back != null) {
            for (ItemStack left : player.getInventory().addItem(back).values()) player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1.0f, 1.3f);
        player.sendActionBar(net.kyori.adventure.text.Component.text("§aTrap taken up"));
        return true;
    }

    private void remove(Trap trap, Entity entity) {
        traps.remove(trap.id);
        for (UUID victim : new ArrayList<>(caught.keySet())) {
            Caught c = caught.get(victim);
            if (c != null && c.trapId().equals(trap.id)) {
                Player player = Bukkit.getPlayer(victim);
                if (player != null) free(player);
                else caught.remove(victim);
            }
        }
        if (entity != null) entity.remove();
    }

    // ---- timer ----

    private void tick() {
        long now = System.currentTimeMillis();
        for (Trap trap : new ArrayList<>(traps.values())) {
            Entity entity = Bukkit.getEntity(trap.id);
            if (entity == null || !entity.isValid()) {
                traps.remove(trap.id);
                continue;
            }
            if (now < trap.armedAt || trap.closed) continue;

            Location at = entity.getLocation();
            for (Player player : at.getWorld().getNearbyPlayers(at, 0.8, 1.3, 0.8)) {
                if (player.isDead() || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) continue;
                if (trap.type == Type.LAND_MINE && settings.mineSneakSafe() && player.isSneaking()) continue;
                trigger(trap, entity, player);
                break;
            }
        }
        tickCaught(now);
    }

    private void trigger(Trap trap, Entity entity, Player victim) {
        Location at = entity.getLocation();
        if (trap.type == Type.LAND_MINE) {
            remove(trap, entity);
            ExplosiveTemplate template = explosives.get(settings.mineExplosive());
            if (template != null) detonation.detonateAt(template, at.clone().add(0.0, 0.2, 0.0), trap.owner);
            return;
        }

        trap.closed = true;
        entity.getPersistentDataContainer().set(closedKey, PersistentDataType.BYTE, (byte) 1);
        Location feet = victim.getLocation();
        if (Math.hypot(feet.getX() - at.getX(), feet.getZ() - at.getZ()) > 0.3) {
            feet.setX(at.getX());
            feet.setZ(at.getZ());
            victim.teleport(feet);
        }
        int ticks = settings.bearHoldSeconds() * 20;
        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 6, false, false, false));
        AttributeInstance jump = victim.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(holdKey);
            jump.addTransientModifier(new AttributeModifier(holdKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
        caught.put(victim.getUniqueId(), new Caught(System.currentTimeMillis() + settings.bearHoldSeconds() * 1000L, trap.id));
        at.getWorld().playSound(at, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1.2f, 0.7f);
        at.getWorld().playSound(at, Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.6f);
        victim.sendMessage("§c[Trap] §fYou are caught in a bear trap!");
        if (settings.bearDamage() > 0) victim.damage(settings.bearDamage());
        if (ThreadLocalRandom.current().nextDouble() < settings.bearBleedChance()) medical.setBleeding(victim, true);
    }

    private void tickCaught(long now) {
        for (UUID id : new ArrayList<>(caught.keySet())) {
            Caught c = caught.get(id);
            Player player = Bukkit.getPlayer(id);
            if (c == null || player == null || !player.isOnline() || player.isDead() || now >= c.until()) {
                if (player != null) free(player);
                else caught.remove(id);
            }
        }
    }

    private void free(Player player) {
        if (caught.remove(player.getUniqueId()) == null) return;
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null) jump.removeModifier(holdKey);
    }

    // ---- lifecycle ----

    /** Quit and death. */
    public void release(Player player) {
        free(player);
    }

    /** The placed traps stay in the world; they are picked up again by {@link #start()}. */
    public void clear() {
        for (Player player : Bukkit.getOnlinePlayers()) free(player);
        caught.clear();
        traps.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
