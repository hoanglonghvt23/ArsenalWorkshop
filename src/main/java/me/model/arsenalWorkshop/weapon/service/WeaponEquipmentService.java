package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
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
        runtimeManager.create(player.getUniqueId(), template, magazine);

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

    public WeaponRuntime getRuntime(Player player) {
        return runtimeManager.get(player.getUniqueId());
    }

}