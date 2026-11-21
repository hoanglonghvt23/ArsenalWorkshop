package me.model.arsenalWorkshop.explosive.data;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

public final class ExplosiveItemData {

    private final NamespacedKey explosiveIdKey;
    private final ExplosiveRegistry explosiveRegistry;

    public ExplosiveItemData(ArsenalWorkshop plugin, ExplosiveRegistry explosiveRegistry) {
        Objects.requireNonNull(plugin, "plugin");

        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.explosiveIdKey = new NamespacedKey(plugin, "explosive_id");
    }

    public void write(ItemStack item, String explosiveId) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(explosiveId, "explosiveId");

        ExplosiveTemplate template = explosiveRegistry.get(explosiveId);
        if (template == null) throw new IllegalArgumentException("Unknown explosive: " + explosiveId);

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        meta.getPersistentDataContainer().set(explosiveIdKey, PersistentDataType.STRING, explosiveId);
        item.setItemMeta(meta);
    }

    public String readExplosiveId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(explosiveIdKey, PersistentDataType.STRING);
    }

    public ExplosiveTemplate readTemplate(ItemStack item) {
        String explosiveId = readExplosiveId(item);
        if (explosiveId == null) return null;

        return explosiveRegistry.get(explosiveId);
    }

    public boolean isExplosive(ItemStack item) {
        String explosiveId = readExplosiveId(item);
        if (explosiveId == null) return false;

        return explosiveRegistry.get(explosiveId) != null;
    }
}