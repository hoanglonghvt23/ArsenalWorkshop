package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public final class WeaponEquipmentService {
    private final WeaponRuntimeManager runtimeManager;
    private final WeaponRegistry weaponRegistry;
    private final WeaponItemData weaponItemData;

    public WeaponEquipmentService(WeaponRuntimeManager runtimeManager, WeaponRegistry weaponRegistry, WeaponItemData weaponItemData) {
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.weaponRegistry = Objects.requireNonNull(weaponRegistry, "weaponRegistry");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
    }

    public boolean equip(Player player, ItemStack item) {
        Objects.requireNonNull(player, "player");
        if (!weaponItemData.isWeapon(item)) {
            return false;
        }
        String weaponId = weaponItemData.readWeaponId(item);
        if (weaponId == null) {
            return false;
        }
        WeaponTemplate template = weaponRegistry.get(weaponId);
        if (template == null || !template.isEnabled()) {
            return false;
        }
        MagazineRuntime magazine = weaponItemData.readMagazine(item);
        WeaponRuntime runtime = runtimeManager.create(player.getUniqueId(), template, magazine);
        runtime.setInternalAmmo(weaponItemData.readInternalAmmo(item));
        runtime.startDraw(System.currentTimeMillis());
        if (template.getEquipTimeMillis() > 0) player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 0.5f, 1.3f);

        return true;
    }

    public void unequip(Player player, ItemStack item) {
        Objects.requireNonNull(player, "player");
        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());
        if (runtime == null) {
            return;
        }
        if (item != null && weaponItemData.isWeapon(item)) {
            weaponItemData.writeMagazine(item, runtime.getMagazine());
        }
        runtimeManager.remove(player.getUniqueId());
    }

    /** True when the live runtime no longer matches the weapon item in hand (the item data is the source of truth). */
    public boolean isOutOfSync(Player player, ItemStack item) {
        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());
        if (runtime == null) return true;

        String weaponId = weaponItemData.readWeaponId(item);
        if (weaponId == null || !runtime.getTemplate().getId().equals(weaponId)) return true;

        MagazineRuntime magazine = runtime.getMagazine();
        String itemMagazineId = weaponItemData.readMagazineId(item);

        if (magazine == null) {
            if (itemMagazineId != null) return true;
        } else if (!magazine.getTemplateId().equals(itemMagazineId) || magazine.getCurrentAmmo() != weaponItemData.readMagazineAmmo(item)) {
            return true;
        }

        return runtime.getInternalAmmo() != weaponItemData.readInternalAmmo(item);
    }

    public WeaponRuntime getRuntime(Player player) {
        return runtimeManager.get(player.getUniqueId());
    }

}