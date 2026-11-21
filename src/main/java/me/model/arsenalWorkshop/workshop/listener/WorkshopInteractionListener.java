package me.model.arsenalWorkshop.workshop.listener;

import dev.lone.itemsadder.api.Events.CustomBlockInteractEvent;
import dev.lone.itemsadder.api.Events.FurnitureInteractEvent;
import me.model.arsenalWorkshop.workshop.service.WorkshopGuiService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;

public final class WorkshopInteractionListener implements Listener {
    private final String workshopItemId;
    private final WorkshopGuiService guiService;

    public WorkshopInteractionListener(String workshopItemId, WorkshopGuiService guiService) {
        this.workshopItemId = Objects.requireNonNull(workshopItemId, "workshopItemId");
        this.guiService = Objects.requireNonNull(guiService, "guiService");

        if (workshopItemId.isBlank()) {
            throw new IllegalArgumentException("Workshop item ID cannot be blank.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCustomBlockInteract(CustomBlockInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!workshopItemId.equals(event.getNamespacedID())) return;

        event.setCancelled(true);
        guiService.openMain(event.getPlayer());
    }

}