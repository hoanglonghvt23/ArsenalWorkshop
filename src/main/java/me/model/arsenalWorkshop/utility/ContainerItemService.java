package me.model.arsenalWorkshop.utility;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.magazine.MagazineItemData;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The ammo pouch and the backpack: an item that opens a bag whose contents are stored in the item itself
 * (PDC, serialized stacks). Every bag item has its own id so the open bag can be found again when it closes; while
 * it is open that item cannot be moved, dropped or swapped, and a bag never goes into another bag.
 */
public final class ContainerItemService {
    private record Def(UtilityItem kind, int rows, boolean magazinesOnly, String title) {
    }

    /** The open bag screen. {@code done} is set once its contents were written back. */
    public static final class Holder implements InventoryHolder {
        final String bagId;
        boolean magazinesOnly;
        boolean done;
        private Inventory inventory;

        Holder(String bagId) {
            this.bagId = bagId;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ItemResolver resolver;
    private final UtilityService utility;
    private final MagazineItemData magazineData;
    private final NamespacedKey idKey;
    private final NamespacedKey dataKey;
    private final List<Def> defs;
    private final Map<UUID, Holder> open = new HashMap<>();

    public ContainerItemService(ArsenalWorkshop plugin, ItemResolver resolver, UtilityService utility, MagazineItemData magazineData, UtilitySettings settings) {
        this.resolver = resolver;
        this.utility = utility;
        this.magazineData = magazineData;
        this.idKey = new NamespacedKey(plugin, "utility_bag_id");
        this.dataKey = new NamespacedKey(plugin, "utility_bag_data");
        this.defs = List.of(
                new Def(UtilityItem.AMMO_POUCH, settings.pouchRows(), true, "Ammo Pouch"),
                new Def(UtilityItem.BACKPACK, settings.backpackRows(), false, "Backpack"));
    }

    private Def defOf(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        for (Def def : defs) if (utility.is(item, def.kind())) return def;
        return null;
    }

    public boolean isBag(ItemStack item) {
        return defOf(item) != null;
    }

    public boolean isOpen(Player player) {
        return open.containsKey(player.getUniqueId());
    }

    private String idOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    /** True for the very bag item that is open for this player. */
    public boolean isOpenBag(Player player, ItemStack item) {
        Holder holder = open.get(player.getUniqueId());
        return holder != null && item != null && holder.bagId.equals(idOf(item));
    }

    public Holder holderOf(Inventory inventory) {
        return inventory.getHolder() instanceof Holder holder ? holder : null;
    }

    /** What the bag of this kind accepts; nothing nests, the pouch only takes magazines. */
    public boolean accepts(Inventory inventory, ItemStack item) {
        if (item == null || item.getType().isAir()) return true;
        if (isBag(item)) return false;
        Holder holder = holderOf(inventory);
        if (holder == null) return true;
        return !holder.magazinesOnly || magazineData.isMagazine(item);
    }

    /** Right click with a bag in the main hand. */
    public boolean open(Player player) {
        if (open.containsKey(player.getUniqueId())) return false;
        ItemStack item = player.getInventory().getItemInMainHand();
        Def def = defOf(item);
        if (def == null) return false;

        ItemMeta meta = item.getItemMeta();
        String id = meta.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        if (id == null) {
            id = UUID.randomUUID().toString();
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
            item.setItemMeta(meta);
            player.getInventory().setItemInMainHand(item);
        }
        Holder holder = new Holder(id);
        holder.magazinesOnly = def.magazinesOnly();
        Inventory inventory = Bukkit.createInventory(holder, def.rows() * 9, Component.text(def.title()));
        holder.inventory = inventory;

        byte[] data = item.getItemMeta().getPersistentDataContainer().get(dataKey, PersistentDataType.BYTE_ARRAY);
        if (data != null) {
            ItemStack[] stored = ItemStack.deserializeItemsFromBytes(data);
            for (int slot = 0; slot < stored.length && slot < inventory.getSize(); slot++) {
                if (stored[slot] != null && !stored[slot].getType().isAir()) inventory.setItem(slot, stored[slot]);
            }
        }
        open.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
        return true;
    }

    /** The screen closed (or the player left): write the contents back into the bag item. */
    public void close(Player player, Inventory inventory) {
        Holder holder = holderOf(inventory);
        if (holder == null || holder.done) return;
        holder.done = true;
        open.remove(player.getUniqueId(), holder);
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (holder.bagId.equals(idOf(item))) {
                player.getInventory().setItem(slot, withContents(item, contents));
                return;
            }
        }
        // The bag item is gone (it should not be possible): give the contents back instead of losing them.
        for (ItemStack stack : contents) {
            if (stack == null || stack.getType().isAir()) continue;
            player.getInventory().addItem(stack).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    /** Death while a bag is open: the drops were already decided, so the bag in the drops (or inventory) gets the contents. */
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Holder holder = open.get(player.getUniqueId());
        if (holder == null || holder.done) return;
        holder.done = true;
        open.remove(player.getUniqueId());
        ItemStack[] contents = holder.inventory.getContents();

        if (event.getKeepInventory()) {
            for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
                ItemStack item = player.getInventory().getItem(slot);
                if (holder.bagId.equals(idOf(item))) {
                    player.getInventory().setItem(slot, withContents(item, contents));
                    return;
                }
            }
            return;
        }
        List<ItemStack> drops = event.getDrops();
        for (int i = 0; i < drops.size(); i++) {
            if (holder.bagId.equals(idOf(drops.get(i)))) {
                drops.set(i, withContents(drops.get(i), contents));
                return;
            }
        }
        for (ItemStack stack : contents) if (stack != null && !stack.getType().isAir()) drops.add(stack);
    }

    /** Reload and shutdown: write every open bag back and close it. */
    public void clear() {
        for (UUID id : Arrays.asList(open.keySet().toArray(new UUID[0]))) {
            Player player = Bukkit.getPlayer(id);
            Holder holder = open.get(id);
            if (player == null || holder == null) continue;
            close(player, holder.inventory);
            player.closeInventory();
        }
        open.clear();
    }

    private ItemStack withContents(ItemStack bag, ItemStack[] contents) {
        ItemStack copy = bag.clone();
        ItemMeta meta = copy.getItemMeta();
        boolean empty = Arrays.stream(contents).allMatch(stack -> stack == null || stack.getType().isAir());
        if (empty) meta.getPersistentDataContainer().remove(dataKey);
        else meta.getPersistentDataContainer().set(dataKey, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(Arrays.stream(contents).map(stack -> stack == null ? new ItemStack(Material.AIR) : stack).toList()));
        copy.setItemMeta(meta);
        return copy;
    }
}
