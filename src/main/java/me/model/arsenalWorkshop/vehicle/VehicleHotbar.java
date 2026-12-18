package me.model.arsenalWorkshop.vehicle;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.function.Consumer;

/**
 * Replaces the driver's hotbar with the cannon controls. The real items are kept in the player's persistent data
 * (not only in memory), so a crash cannot lose them: they come back on the next join.
 */
public final class VehicleHotbar {
    public enum Control { FIRE, STORAGE, EMPTY, ZOOM, NIGHT_VISION, RETURN, DETONATE, MARK, ABILITY }

    private static final int SIZE = 9;

    private final NamespacedKey stashKey;
    private final NamespacedKey controlKey;
    /** Lets the weapon system let go of the held weapon before it is moved away, and pick it up again afterwards. */
    private final Consumer<Player> beforeTake;
    private final Consumer<Player> afterRestore;

    public VehicleHotbar(Plugin plugin, Consumer<Player> beforeTake, Consumer<Player> afterRestore) {
        this.stashKey = new NamespacedKey(plugin, "vehicle_hotbar");
        this.controlKey = new NamespacedKey(plugin, "vehicle_control");
        this.beforeTake = beforeTake;
        this.afterRestore = afterRestore;
    }

    public boolean isActive(Player player) {
        return player.getPersistentDataContainer().has(stashKey, PersistentDataType.BYTE_ARRAY);
    }

    public void take(Player player, boolean rocketPods) {
        if (isActive(player)) return;
        stash(player);

        PlayerInventory inventory = player.getInventory();
        inventory.setItem(0, control(Material.FIRE_CHARGE, Control.FIRE, rocketPods ? "Rockets" : "Cannon",
                rocketPods ? "Right click: fire | Left click: gun view | F: reload (landed)" : "Right click: fire | Left click: sight | F: reload"));
        inventory.setItem(1, control(Material.CHEST, Control.STORAGE, "Storage", "Click to open the vehicle storage"));
        fill(inventory, 2);
    }

    /** The drone pilot's controls. */
    public void takeDrone(Player player, boolean warhead, boolean marker, String ability) {
        if (isActive(player)) return;
        stash(player);

        PlayerInventory inventory = player.getInventory();
        inventory.setItem(0, warhead
                ? control(Material.TNT, Control.DETONATE, "Detonate", "Left click: blow up (also with an empty hand)")
                : control(Material.AMETHYST_SHARD, Control.ZOOM, "Zoom", "Right click: toggle"));
        inventory.setItem(1, control(Material.GLOWSTONE_DUST, Control.NIGHT_VISION, "Night vision", "Right click: toggle"));
        inventory.setItem(2, control(Material.BARRIER, Control.RETURN, "Return", "Right click: end the flight"));
        fill(inventory, 3);
        if (marker) inventory.setItem(3, control(Material.SPECTRAL_ARROW, Control.MARK, "Mark target", "Right click: light up what you look at"));
        if (ability != null) inventory.setItem(4, control(Material.HOPPER, Control.ABILITY, ability, "Right click: use"));
        inventory.setItem(SIZE - 1, null); // an empty hand: a held item would show on the invisible pilot
        inventory.setHeldItemSlot(SIZE - 1);
    }

    private void fill(PlayerInventory inventory, int from) {
        for (int slot = from; slot < SIZE; slot++) inventory.setItem(slot, control(Material.GRAY_STAINED_GLASS_PANE, Control.EMPTY, " ", null));
        inventory.setHeldItemSlot(0);
    }

    private void stash(Player player) {
        beforeTake.accept(player);

        PlayerInventory inventory = player.getInventory();
        ItemStack[] stash = new ItemStack[SIZE];
        for (int slot = 0; slot < SIZE; slot++) {
            ItemStack item = inventory.getItem(slot);
            stash[slot] = item == null ? ItemStack.empty() : item.clone();
        }
        player.getPersistentDataContainer().set(stashKey, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(stash));
    }

    /** The control held in the main hand, or null. */
    public Control held(Player player) {
        return read(player.getInventory().getItemInMainHand());
    }

    public void restore(Player player) {
        if (!isActive(player)) return;
        ItemStack[] stash = removeControls(player);

        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < stash.length; slot++) {
            if (stash[slot] == null || stash[slot].isEmpty()) continue;

            ItemStack current = inventory.getItem(slot);
            if (current == null || current.isEmpty()) inventory.setItem(slot, stash[slot]);
            else inventory.addItem(stash[slot]).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
        afterRestore.accept(player);
    }

    /** Death without keepInventory: the controls leave the drops and the real hotbar drops instead. */
    public void dropOnDeath(Player player, List<ItemStack> drops) {
        if (!isActive(player)) return;
        drops.removeIf(item -> read(item) != null);

        for (ItemStack item : removeControls(player)) {
            if (item != null && !item.isEmpty()) drops.add(item);
        }
    }

    /** Removes the control items and returns the stashed hotbar; only call while {@link #isActive}. */
    private ItemStack[] removeControls(Player player) {
        byte[] bytes = player.getPersistentDataContainer().get(stashKey, PersistentDataType.BYTE_ARRAY);

        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (read(inventory.getItem(slot)) != null) inventory.setItem(slot, null);
        }
        ItemStack[] stash = ItemStack.deserializeItemsFromBytes(bytes);
        player.getPersistentDataContainer().remove(stashKey);
        return stash;
    }

    private Control read(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return null;
        String name = item.getItemMeta().getPersistentDataContainer().get(controlKey, PersistentDataType.STRING);
        return name == null ? null : Control.valueOf(name);
    }

    private ItemStack control(Material material, Control control, String name, String hint) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            if (hint != null) meta.lore(List.of(Component.text(hint, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            meta.getPersistentDataContainer().set(controlKey, PersistentDataType.STRING, control.name());
        });
        return item;
    }
}
