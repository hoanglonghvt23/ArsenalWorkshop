package me.model.arsenalWorkshop.weapon.listener;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.service.*;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Objects;

public final class WeaponEquipmentListener implements Listener {
    private final WeaponEquipmentService equipmentService;
    private final WeaponItemData weaponItemData;
    private final WeaponHudService hudService;
    private final SchedulerManager schedulerManager;
    private final WeaponTriggerService triggerService;
    private final WeaponService weaponService;
    private final WeaponScopeService scopeService;

    public WeaponEquipmentListener(
            WeaponEquipmentService equipmentService,
            WeaponService weaponService,
            WeaponItemData weaponItemData,
            WeaponHudService hudService,
            SchedulerManager schedulerManager,
            WeaponTriggerService triggerService,
            WeaponScopeService scopeService
    ) {
        this.equipmentService = Objects.requireNonNull(equipmentService, "equipmentService");
        this.weaponService = Objects.requireNonNull(weaponService, "weaponService");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
        this.hudService = Objects.requireNonNull(hudService, "hudService");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
        this.triggerService = Objects.requireNonNull(triggerService, "triggerService");
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService");
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        PlayerInventory inventory = player.getInventory();

        ItemStack previousItem = inventory.getItem(event.getPreviousSlot());
        ItemStack newItem = inventory.getItem(event.getNewSlot());

        triggerService.stop(player);
        weaponService.cancelReload(player);
        scopeService.disable(player);
        equipmentService.unequip(player, previousItem);
        hudService.stop(player);

        if (weaponItemData.isWeapon(newItem) && equipmentService.equip(player, newItem)) hudService.start(player);
    }

    /** Moving, swapping or replacing items can change what is in the main hand without a held-slot event. */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleResync(player);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleResync(player);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) scheduleResync(player);
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        scheduleResync(event.getPlayer());
    }

    private void scheduleResync(Player player) {
        schedulerManager.runLater(() -> resync(player), 1L);
    }

    private void resync(Player player) {
        if (!player.isOnline()) return;

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        WeaponRuntime runtime = equipmentService.getRuntime(player);

        if (!weaponItemData.isWeapon(mainHand)) {
            if (runtime == null) return;

            triggerService.stop(player);
            weaponService.cancelReload(player);
            scopeService.disable(player);
            equipmentService.unequip(player, null);
            hudService.stop(player);
            return;
        }

        if (!equipmentService.isOutOfSync(player, mainHand)) {
            if (runtime != null) hudService.update(player);
            return;
        }

        triggerService.stop(player);
        weaponService.cancelReload(player);
        scopeService.disable(player);
        equipmentService.unequip(player, null);
        hudService.stop(player);

        if (equipmentService.equip(player, mainHand)) hudService.start(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        triggerService.stop(player);
        weaponService.cancelReload(player);
        scopeService.disable(player);
        equipmentService.unequip(player, item);
        hudService.stop(player);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack droppedItem = event.getItemDrop().getItemStack();

        if (!weaponItemData.isWeapon(droppedItem)) return;

        triggerService.stop(player);
        weaponService.cancelReload(player);
        scopeService.disable(player);

        schedulerManager.runLater(() -> refreshHeldWeapon(player), 1L);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        ItemStack pickedItem = event.getItem().getItemStack();

        if (!weaponItemData.isWeapon(pickedItem)) return;

        schedulerManager.runLater(() -> refreshHeldWeapon(player), 1L);
    }

    private void refreshHeldWeapon(Player player) {
        if (!player.isOnline()) return;

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        WeaponRuntime runtime = equipmentService.getRuntime(player);

        if (!weaponItemData.isWeapon(mainHand)) {
            if (runtime != null) equipmentService.unequip(player, null);
            hudService.stop(player);
            return;
        }

        String weaponId = weaponItemData.readWeaponId(mainHand);

        if (runtime != null && runtime.getTemplate().getId().equals(weaponId)) {
            hudService.start(player);
            hudService.update(player);
            return;
        }

        if (runtime != null) equipmentService.unequip(player, null);

        if (equipmentService.equip(player, mainHand)) hudService.start(player);
        else hudService.stop(player);
    }
}
