package me.model.arsenalWorkshop.ammunition.data;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

public final class AmmunitionItemData {
    private final NamespacedKey ammunitionIdKey;

    public AmmunitionItemData(ArsenalWorkshop plugin) {
        Objects.requireNonNull(plugin, "plugin");
        this.ammunitionIdKey = new NamespacedKey(plugin, "ammunition_id");
    }

    public void write(ItemStack item, String ammunitionId) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(ammunitionId, "ammunitionId");
        ItemMeta meta = item.getItemMeta();

        if (meta == null) {
            return;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(ammunitionIdKey, PersistentDataType.STRING, ammunitionId);
        item.setItemMeta(meta);
    }

    public String readAmmunitionId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        return container.get(ammunitionIdKey, PersistentDataType.STRING);
    }

    public boolean isAmmunition(ItemStack item) {
        return readAmmunitionId(item) != null;
    }
}