package me.model.arsenalWorkshop.weapon.listener;

import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import me.model.arsenalWorkshop.weapon.service.*;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.type.FireResult;
import me.model.arsenalWorkshop.weapon.type.ReloadResult;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.Objects;

public final class WeaponInteractionListener implements Listener {
    private final WeaponService weaponService;
    private final WeaponEquipmentService equipmentService;
    private final WeaponItemData weaponItemData;
    private final WeaponHudService hudService;
    private final WeaponTriggerService triggerService;
    private final WeaponScopeService scopeService;
    private final java.util.function.Predicate<Player> busy;

    public WeaponInteractionListener(
            WeaponService weaponService,
            WeaponTriggerService triggerService,
            WeaponEquipmentService equipmentService,
            WeaponItemData weaponItemData,
            WeaponHudService hudService,
            WeaponScopeService scopeService,
            java.util.function.Predicate<Player> busy
    ) {
        this.busy = Objects.requireNonNull(busy, "busy");
        this.weaponService = Objects.requireNonNull(weaponService, "weaponService");
        this.triggerService = Objects.requireNonNull(triggerService, "triggerService");
        this.equipmentService = Objects.requireNonNull(equipmentService, "equipmentService");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
        this.hudService = Objects.requireNonNull(hudService, "hudService");
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        if (!weaponItemData.isWeapon(item)) return;

        // Busy (repairing a weapon): the weapon must not react at all.
        if (busy.test(player)) {
            event.setCancelled(true);
            return;
        }

        Action action = event.getAction();

        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);

            WeaponRuntime runtime = equipmentService.getRuntime(player);
            if (player.isSneaking() && runtime != null && runtime.hasMultipleFireModes()) {
                switchFireMode(player, runtime);
                return;
            }

            scopeService.toggle(player);
            return;
        }

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        event.setCancelled(true);

        triggerService.press(player);
        hudService.update(player);
    }
    /** Shift + left click: switch to the next fire mode declared for this weapon. */
    private void switchFireMode(Player player, WeaponRuntime runtime) {
        triggerService.stop(player);
        runtime.cycleFireMode();
        player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.8f, 1.4f);
        hudService.showFireMode(player);
    }

    @EventHandler
    public void onStopUsingItem(PlayerStopUsingItemEvent event) {
        Player player = event.getPlayer();

        if (!weaponItemData.isWeapon(event.getItem())) return;

        triggerService.release(player);
    }

    @EventHandler
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        WeaponRuntime runtime = equipmentService.getRuntime(player);

        if (runtime == null) return;

        event.setCancelled(true);

        triggerService.stop(player);
        scopeService.disable(player);

        if (runtime.isUnjamming()) {
            hudService.update(player);
            return;
        }

        if (runtime.isJammed()) {
            weaponService.unjam(player);
            hudService.update(player);
            return;
        }

        if (runtime.isReloading()) {
            weaponService.cancelReload(player);
            hudService.update(player);
            return;
        }

        weaponService.reload(player);
        hudService.update(player);
    }
}
