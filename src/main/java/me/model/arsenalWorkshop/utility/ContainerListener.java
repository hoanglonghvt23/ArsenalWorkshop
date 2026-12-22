package me.model.arsenalWorkshop.utility;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Keeps an open bag safe: its own item cannot be touched, and only accepted items go in. */
public final class ContainerListener implements Listener {
    private final ContainerItemService containers;

    public ContainerListener(ContainerItemService containers) {
        this.containers = containers;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (containers.holderOf(top) == null || !(event.getWhoClicked() instanceof Player player)) return;

        ItemStack cursor = event.getCursor();
        ItemStack current = event.getCurrentItem();
        if (containers.isOpenBag(player, current) || containers.isOpenBag(player, cursor)) {
            event.setCancelled(true);
            return;
        }
        ItemStack hotbar = null;
        if (event.getClick().isKeyboardClick()) {
            int button = event.getHotbarButton();
            hotbar = button >= 0 ? player.getInventory().getItem(button) : player.getInventory().getItemInOffHand();
            if (containers.isOpenBag(player, hotbar)) {
                event.setCancelled(true);
                return;
            }
        }
        boolean topClick = event.getClickedInventory() == top;
        InventoryAction action = event.getAction();
        switch (action) {
            case MOVE_TO_OTHER_INVENTORY -> {
                if (!topClick && !containers.accepts(top, current)) event.setCancelled(true);
            }
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> {
                if (topClick && !containers.accepts(top, cursor)) event.setCancelled(true);
            }
            case HOTBAR_SWAP, HOTBAR_MOVE_AND_READD -> {
                if (topClick && !containers.accepts(top, hotbar)) event.setCancelled(true);
            }
            default -> {
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (containers.holderOf(top) == null) return;
        boolean intoTop = event.getRawSlots().stream().anyMatch(slot -> slot < top.getSize());
        if (intoTop && (!containers.accepts(top, event.getOldCursor()) || containers.isBag(event.getOldCursor()))) event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) containers.close(player, event.getInventory());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (containers.isOpenBag(event.getPlayer(), event.getItemDrop().getItemStack())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (containers.isOpen(event.getPlayer())) event.setCancelled(true);
    }
}
