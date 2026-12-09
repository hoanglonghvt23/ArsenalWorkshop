package me.model.arsenalWorkshop.repair;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.service.WeaponDurabilityService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Gun maintenance: a repair kit dragged onto a weapon in the inventory starts a timed repair. The kit is
 * taken out of the stack for the duration, the player is frozen (see {@link RepairListener}), and when the
 * time is up the weapon is back to full durability and the kit has one use less (it vanishes at 0).
 * One timer exists only while somebody is repairing.
 */
public final class RepairService {
    private static final long TICK_PERIOD = 2L;
    private static final int BAR_WIDTH = 20;

    private final ArsenalWorkshop plugin;
    private final SchedulerManager schedulerManager;
    private final ItemResolver itemResolver;
    private final WeaponItemData weaponItemData;
    private final WeaponDurabilityService durabilityService;
    private final RepairSettings settings;
    private final NamespacedKey usesKey;

    private final Map<UUID, Session> sessions = new HashMap<>();
    private BukkitTask task;

    private static final class Session {
        final int slot;
        final ItemStack kit;
        final int totalTicks;
        /** The vehicle being repaired, or null for the weapon in {@link #slot}. */
        final RepairTarget target;
        int elapsed;

        Session(int slot, ItemStack kit, int totalTicks, RepairTarget target) {
            this.target = target;
            this.slot = slot;
            this.kit = kit;
            this.totalTicks = totalTicks;
        }
    }

    public RepairService(ArsenalWorkshop plugin, SchedulerManager schedulerManager, ItemResolver itemResolver,
                         WeaponItemData weaponItemData, WeaponDurabilityService durabilityService, RepairSettings settings) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
        this.durabilityService = Objects.requireNonNull(durabilityService, "durabilityService");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.usesKey = new NamespacedKey(plugin, "repair_kit_uses");
    }

    public boolean isKit(ItemStack item) {
        return item != null && !item.getType().isAir() && itemResolver.matches(item, settings.kitItem());
    }

    public boolean isVehicleKit(ItemStack item) {
        return item != null && !item.getType().isAir() && itemResolver.matches(item, settings.vehicleKitItem());
    }

    public boolean isRepairing(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /** Called one tick after a kit was dropped on a weapon slot. Does nothing unless all conditions still hold. */
    public void start(Player player, int slot) {
        if (!player.isOnline() || isRepairing(player)) return;

        ItemStack cursor = player.getItemOnCursor();
        ItemStack weapon = player.getInventory().getItem(slot);

        if (!isKit(cursor) || !weaponItemData.isWeapon(weapon)) return;

        double remaining = durabilityService.remaining(weapon);
        if (remaining >= 1.0) {
            player.sendMessage(Component.text("This weapon is already in perfect condition.", NamedTextColor.YELLOW));
            return;
        }
        if (!player.isOnGround()) {
            player.sendMessage(Component.text("Stand on the ground to repair a weapon.", NamedTextColor.RED));
            return;
        }

        double seconds = Math.max(settings.minSeconds(), settings.fullSeconds() * (1.0 - remaining));
        int ticks = (int) Math.ceil(seconds * 20.0);

        ItemStack kit = cursor.clone();
        kit.setAmount(1);
        if (cursor.getAmount() <= 1) player.setItemOnCursor(null);
        else cursor.setAmount(cursor.getAmount() - 1);

        player.closeInventory();
        sessions.put(player.getUniqueId(), new Session(slot, kit, ticks, null));
        player.sendMessage(Component.text("Repairing... stay still (" + String.format("%.1f", ticks / 20.0) + "s).", NamedTextColor.GRAY));

        if (task == null) task = schedulerManager.runTimer(this::tick, TICK_PERIOD, TICK_PERIOD);
    }

    /** Right click with a kit on a vehicle: the time depends on how much health is missing. */
    public void start(Player player, RepairTarget target) {
        if (target == null || isRepairing(player)) return;

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isVehicleKit(hand)) return;

        double missing = 1.0 - target.health() / target.maxHealth();
        if (missing <= 0.0) {
            player.sendMessage(Component.text("This vehicle is already in perfect condition.", NamedTextColor.YELLOW));
            return;
        }
        if (!player.isOnGround() || player.isInsideVehicle()) {
            player.sendMessage(Component.text("Stand on the ground to repair a vehicle.", NamedTextColor.RED));
            return;
        }

        int ticks = (int) Math.ceil(Math.max(settings.minSeconds(), target.fullSeconds() * missing) * 20.0);

        ItemStack kit = hand.clone();
        kit.setAmount(1);
        hand.setAmount(hand.getAmount() - 1);

        sessions.put(player.getUniqueId(), new Session(-1, kit, ticks, target));
        player.sendMessage(Component.text(String.format("Repairing the vehicle (%d / %d HP)... stay still (%.1fs).",
                (int) Math.ceil(target.health()), (int) target.maxHealth(), ticks / 20.0), NamedTextColor.GRAY));

        if (task == null) task = schedulerManager.runTimer(this::tick, TICK_PERIOD, TICK_PERIOD);
    }

    /** Stops the repair and gives the kit back unchanged. */
    public void cancel(Player player, String reason) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) return;

        giveBack(player, session.kit);
        if (reason != null) player.sendMessage(Component.text("Repair cancelled: " + reason, NamedTextColor.RED));
        stopTimerIfIdle();
    }

    /** The player died mid repair: the kit goes into the drops instead of an inventory that is being emptied. */
    public void dropKit(Player player, List<ItemStack> drops) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) return;

        drops.add(session.kit);
        stopTimerIfIdle();
    }

    /** Gameplay shutdown or reload: everybody gets their kit back. */
    public void clear() {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) cancel(player, "plugin reloaded.");
        }
        sessions.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        Iterator<Map.Entry<UUID, Session>> iterator = sessions.entrySet().iterator();
        List<Player> finished = new ArrayList<>();
        List<Player> lost = new ArrayList<>();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Session> entry = iterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            Session session = entry.getValue();

            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }
            boolean present = session.target != null
                    ? session.target.canContinue(player)
                    : weaponItemData.isWeapon(player.getInventory().getItem(session.slot));
            if (!present) {
                lost.add(player);
                continue;
            }

            session.elapsed += (int) TICK_PERIOD;
            if (session.elapsed >= session.totalTicks) finished.add(player);
            else showProgress(player, session);
        }

        // Done after the loop: both calls remove from the map.
        for (Player player : lost) cancel(player, "the target moved or is gone.");
        for (Player player : finished) finish(player);
        stopTimerIfIdle();
    }

    private void finish(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) return;

        String done;
        if (session.target != null) {
            session.target.restore();
            done = "Vehicle repaired";
        } else {
            ItemStack weapon = player.getInventory().getItem(session.slot);
            weaponItemData.writeShotCount(weapon, 0);

            ItemMeta meta = weapon.getItemMeta();
            if (meta instanceof Damageable damageable) {
                damageable.setDamage(0);
                weapon.setItemMeta(damageable);
            }
            done = "Weapon repaired";
        }

        int left = usesLeft(session.kit) - 1;
        player.playSound(player.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 1.0f, 1.2f);
        player.sendActionBar(Component.text(done, NamedTextColor.GREEN));

        if (left > 0) {
            writeUses(session.kit, left);
            giveBack(player, session.kit);
            player.sendMessage(Component.text(done + ". Kit uses left: " + left + " / " + settings.uses(), NamedTextColor.GREEN));
        } else {
            player.sendMessage(Component.text(done + ". The repair kit is used up.", NamedTextColor.GREEN));
        }
    }

    private void showProgress(Player player, Session session) {
        double progress = (double) session.elapsed / session.totalTicks;
        int filled = (int) Math.round(progress * BAR_WIDTH);

        player.sendActionBar(Component.text("Repairing  ", NamedTextColor.GRAY)
                .append(Component.text("|".repeat(filled), NamedTextColor.GREEN))
                .append(Component.text("|".repeat(BAR_WIDTH - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text("  " + (int) (progress * 100) + "%", NamedTextColor.GRAY)));

        if (session.elapsed % 8 == 0) player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, 0.6f, 1.4f);
    }

    private void giveBack(Player player, ItemStack kit) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(kit);
        leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

    private void stopTimerIfIdle() {
        if (sessions.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    /**
     * Uses left on the kit. A kit with a durability bar (the intended setup) is worn through the bar, one point
     * per use; otherwise the count is kept in the PersistentDataContainer and the lore. A fresh kit has all uses.
     */
    public int usesLeft(ItemStack kit) {
        ItemMeta meta = kit.getItemMeta();

        if (meta instanceof Damageable damageable) {
            int max = damageable.hasMaxDamage() ? damageable.getMaxDamage() : kit.getType().getMaxDurability();
            if (max > 0) return max - damageable.getDamage();
        }

        Integer stored = meta == null ? null : meta.getPersistentDataContainer().get(usesKey, PersistentDataType.INTEGER);
        return stored == null ? settings.uses() : stored;
    }

    /** Spends one use of a kit; returns the worn kit, or null when that was the last use. */
    public ItemStack consumeUse(ItemStack kit) {
        int left = usesLeft(kit) - 1;
        if (left <= 0) return null;

        ItemStack worn = kit.clone();
        writeUses(worn, left);
        return worn;
    }

    private void writeUses(ItemStack kit, int uses) {
        ItemMeta meta = kit.getItemMeta();

        if (meta instanceof Damageable damageable) {
            int max = damageable.hasMaxDamage() ? damageable.getMaxDamage() : kit.getType().getMaxDurability();
            if (max > 0) {
                damageable.setDamage(Math.max(0, max - uses));
                kit.setItemMeta(damageable);
                return;
            }
        }

        meta.getPersistentDataContainer().set(usesKey, PersistentDataType.INTEGER, uses);

        List<Component> lore = new ArrayList<>();
        if (meta.hasLore() && meta.lore() != null) {
            for (Component line : meta.lore()) {
                if (!PlainTextComponentSerializer.plainText().serialize(line).startsWith("Uses:")) lore.add(line);
            }
        }
        lore.add(Component.text("Uses: " + uses + " / " + settings.uses(), NamedTextColor.GRAY)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        meta.lore(lore);

        kit.setItemMeta(meta);
    }
}
