package me.model.arsenalWorkshop.airsupport.listener;

import me.model.arsenalWorkshop.airsupport.AirSupportService;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import me.model.arsenalWorkshop.airsupport.gui.AirSupportDialogService;
import me.model.arsenalWorkshop.airsupport.runtime.SupplyDropRuntime;
import me.model.arsenalWorkshop.airsupport.supply.SupplyChestManager;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Radio interaction (opens the coordinate dialog) and supply chest events.
 * Accepted requests live in the registry, so quitting or dying never cancels them.
 */
public final class AirSupportListener implements Listener {
    public static final String PERMISSION_SUPPLY = "arsenal.airsupport.supplydrop";
    public static final String PERMISSION_STRIKE = "arsenal.airsupport.airstrike";

    private final AirSupportService service;
    private final AirSupportDialogService dialogService;
    private final SupplyChestManager chestManager;
    private final SchedulerManager schedulerManager;

    public AirSupportListener(
            AirSupportService service,
            AirSupportDialogService dialogService,
            SupplyChestManager chestManager,
            SchedulerManager schedulerManager
    ) {
        this.service = Objects.requireNonNull(service, "service");
        this.dialogService = Objects.requireNonNull(dialogService, "dialogService");
        this.chestManager = Objects.requireNonNull(chestManager, "chestManager");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
    }

    // ---------------------------------------------------------------- radios

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;

        AirSupportSettings.Radio radio = service.identifyRadio(item);
        if (radio == null) return;

        event.setCancelled(true);
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);

        Player player = event.getPlayer();
        String permission = radio.type() == AirSupportType.SUPPLY_DROP ? PERMISSION_SUPPLY : PERMISSION_STRIKE;

        if (!player.hasPermission(permission)) {
            player.sendMessage(ChatColor.RED + "You do not have permission to use this radio.");
            return;
        }

        int remaining = service.cooldownRemaining(player.getUniqueId(), radio);

        if (remaining > 0) {
            player.sendMessage(ChatColor.RED + "The radio is on cooldown: " + remaining + "s remaining.");
            return;
        }

        dialogService.open(player, radio);
    }

    // ---------------------------------------------------------------- supply chests

    @EventHandler
    public void onChestClose(InventoryCloseEvent event) {
        Location location = event.getInventory().getLocation();
        if (location == null) return;

        SupplyDropRuntime drop = chestManager.find(location.getBlock());
        if (drop != null) drop.requestCheck();
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        SupplyDropRuntime drop = chestManager.find(block);

        if (drop != null) chestManager.forget(drop);
    }
}
