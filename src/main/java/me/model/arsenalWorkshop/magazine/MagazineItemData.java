package me.model.arsenalWorkshop.magazine;

import dev.lone.itemsadder.api.CustomStack;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.item.TooltipBars;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MagazineItemData {
    private static final String AMMO_LORE_PREFIX = "Ammo: ";

    private final NamespacedKey magazineIdKey;
    private final NamespacedKey currentAmmoKey;
    private final MagazineRegistry magazineRegistry;

    public MagazineItemData(
            ArsenalWorkshop plugin,
            MagazineRegistry magazineRegistry
    ) {
        Objects.requireNonNull(plugin, "plugin");

        this.magazineRegistry = Objects.requireNonNull(magazineRegistry, "magazineRegistry");
        this.magazineIdKey = new NamespacedKey(plugin, "magazine_id");
        this.currentAmmoKey = new NamespacedKey(plugin, "current_ammo");
    }

    public void write(ItemStack item, String magazineId, int currentAmmo) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(magazineId, "magazineId");

        MagazineTemplate template = magazineRegistry.get(magazineId);
        if (template == null) throw new IllegalArgumentException("Unknown magazine: " + magazineId);

        int ammo = Math.max(0, Math.min(currentAmmo, template.getCapacity()));

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(magazineIdKey, PersistentDataType.STRING, magazineId);
        container.set(currentAmmoKey, PersistentDataType.INTEGER, ammo);

        updateAmmoLore(meta, ammo, template.getCapacity());

        item.setItemMeta(meta);
    }

    public String readMagazineId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;

        return item.getItemMeta()
                .getPersistentDataContainer()
                .get(magazineIdKey, PersistentDataType.STRING);
    }

    public int readCurrentAmmo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;

        Integer currentAmmo = item.getItemMeta()
                .getPersistentDataContainer()
                .get(currentAmmoKey, PersistentDataType.INTEGER);

        return currentAmmo != null ? Math.max(0, currentAmmo) : 0;
    }

    public boolean isMagazine(ItemStack item) {
        return readMagazineId(item) != null;
    }

    public MagazineRuntime readRuntime(ItemStack item) {
        String magazineId = readMagazineId(item);
        if (magazineId == null) return null;

        MagazineTemplate template = magazineRegistry.get(magazineId);
        if (template == null) return null;

        int currentAmmo = Math.min(
                readCurrentAmmo(item),
                template.getCapacity()
        );

        return new MagazineRuntime(
                magazineId,
                currentAmmo
        );
    }

    public void writeRuntime(ItemStack item, MagazineRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");
        write(item, runtime.getTemplateId(), runtime.getCurrentAmmo());
    }

    private void updateAmmoLore(ItemMeta meta, int currentAmmo, int capacity) {
        List<String> lore = meta.hasLore() ? new ArrayList<>(Objects.requireNonNull(meta.getLore())) : new ArrayList<>();
        lore.removeIf(line -> {
            String stripped = ChatColor.stripColor(line);
            return stripped != null && (stripped.startsWith(AMMO_LORE_PREFIX) || stripped.startsWith("Rounds"));
        });

        double ratio = capacity <= 0 ? 0.0 : (double) currentAmmo / capacity;
        String color = ratio > 0.5 ? "&a" : ratio > 0.2 ? "&e" : "&c";
        lore.add(ChatColor.translateAlternateColorCodes('&', TooltipBars.bar("Rounds", ratio, color)));
        lore.add(ChatColor.GRAY + AMMO_LORE_PREFIX + ChatColor.WHITE + currentAmmo + " / " + capacity);
        meta.setLore(lore);
    }
}