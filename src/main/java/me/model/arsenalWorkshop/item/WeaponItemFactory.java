package me.model.arsenalWorkshop.item;

import dev.lone.itemsadder.api.ItemsAdder;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class WeaponItemFactory {
    private final ArsenalWorkshop plugin;
    private final WeaponItemRegistry registry;

    private final WeaponRegistry weaponRegistry;
    private final WeaponTooltipBuilder tooltipBuilder;

    public WeaponItemFactory(ArsenalWorkshop plugin, WeaponItemRegistry registry, WeaponRegistry weaponRegistry, MagazineRegistry magazineRegistry) {
        this.tooltipBuilder = new WeaponTooltipBuilder(Objects.requireNonNull(magazineRegistry, "magazineRegistry"));
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.weaponRegistry = Objects.requireNonNull(weaponRegistry, "weaponRegistry");
    }

    public ItemStack create(String itemId) {
        WeaponItemMapping mapping = registry.get(itemId);
        if (mapping == null) {
            throw new IllegalArgumentException("Unknown weapon item mapping: " + itemId);
        }
        ItemStack item = ItemsAdder.getCustomItem(itemId);
        if (item == null) {
            throw new IllegalArgumentException("ItemsAdder item could not be created: " + itemId);
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(new NamespacedKey(plugin, "item_type"), PersistentDataType.STRING, "weapon");
        pdc.set(new NamespacedKey(plugin, "weapon_id"), PersistentDataType.STRING, mapping.getWeaponId());
        if (mapping.getProjectileVisual() != null) {
            pdc.set(new NamespacedKey(plugin, "projectile_visual"), PersistentDataType.STRING, mapping.getProjectileVisual());
        }
        WeaponTemplate weapon = weaponRegistry.get(mapping.getWeaponId());
        if (weapon != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
                lore.addAll(meta.getLore());
            }
            lore.addAll(tooltipBuilder.build(weapon));
            meta.setLore(lore);
        }
        item.setItemMeta(meta);
        return item;
    }
}