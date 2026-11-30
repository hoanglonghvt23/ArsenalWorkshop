package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;


public final class WeaponItemData {
    private final NamespacedKey weaponIdKey;
    private final NamespacedKey magazineIdKey;
    private final NamespacedKey magazineAmmoKey;
    private final NamespacedKey projectileVisualKey;
    private final NamespacedKey internalAmmoKey;
    private final NamespacedKey shotCountKey;

    public WeaponItemData(ArsenalWorkshop plugin) {
        Objects.requireNonNull(plugin, "plugin");

        this.weaponIdKey = new NamespacedKey(plugin, "weapon_id");
        this.magazineIdKey = new NamespacedKey(plugin, "weapon_magazine_id");
        this.magazineAmmoKey = new NamespacedKey(plugin, "weapon_magazine_ammo");
        this.projectileVisualKey = new NamespacedKey(plugin, "projectile_visual");
        this.internalAmmoKey = new NamespacedKey(plugin, "internal_ammo");
        this.shotCountKey = new NamespacedKey(plugin, "durability_shots");
    }

    public void writeWeapon(ItemStack item, String weaponId) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(weaponId, "weaponId");

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(weaponIdKey, PersistentDataType.STRING, weaponId);
        item.setItemMeta(meta);
    }

    public String readWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        return container.get(weaponIdKey, PersistentDataType.STRING);
    }

    public boolean isWeapon(ItemStack item) {
        return readWeaponId(item) != null;
    }

    public void writeMagazine(ItemStack item, MagazineRuntime magazine) {
        Objects.requireNonNull(item, "item");
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        PersistentDataContainer container = meta.getPersistentDataContainer();
        if (magazine == null) {
            container.remove(magazineIdKey);
            container.remove(magazineAmmoKey);
        } else {
            container.set(magazineIdKey, PersistentDataType.STRING, magazine.getTemplateId());
            container.set(magazineAmmoKey, PersistentDataType.INTEGER, magazine.getCurrentAmmo());
        }
        item.setItemMeta(meta);
    }

    public String readMagazineId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        return container.get(magazineIdKey, PersistentDataType.STRING);
    }

    public int readMagazineAmmo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }

        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        Integer ammo = container.get(magazineAmmoKey, PersistentDataType.INTEGER);

        return ammo != null ? Math.max(0, ammo) : 0;
    }

    public MagazineRuntime readMagazine(ItemStack item) {
        String magazineId = readMagazineId(item);
        if (magazineId == null) {
            return null;
        }
        int currentAmmo = readMagazineAmmo(item);
        return new MagazineRuntime(magazineId, currentAmmo);
    }

    public String readProjectileVisual(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();

        if (meta == null) {
            return null;
        }

        return meta.getPersistentDataContainer().get(projectileVisualKey, PersistentDataType.STRING);
    }

    public void writeInternalAmmo(ItemStack item, int ammo) {
        Objects.requireNonNull(item, "item");
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(internalAmmoKey, PersistentDataType.INTEGER, Math.max(0, ammo));
        item.setItemMeta(meta);
    }

    public int readInternalAmmo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer ammo = item.getItemMeta().getPersistentDataContainer().get(internalAmmoKey, PersistentDataType.INTEGER);
        return ammo != null ? Math.max(0, ammo) : 0;
    }

    public void writeShotCount(ItemStack item, int shots) {
        Objects.requireNonNull(item, "item");
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(shotCountKey, PersistentDataType.INTEGER, Math.max(0, shots));
        item.setItemMeta(meta);
    }

    public int readShotCount(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer shots = item.getItemMeta().getPersistentDataContainer().get(shotCountKey, PersistentDataType.INTEGER);
        return shots != null ? Math.max(0, shots) : 0;
    }

    public boolean hasMagazine(ItemStack item) {
        return readMagazineId(item) != null;
    }

    public void clearMagazine(ItemStack item) {
        writeMagazine(item, null);
    }
}