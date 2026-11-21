package me.model.arsenalWorkshop.explosive.listener;

import me.model.arsenalWorkshop.explosive.data.ExplosiveItemData;
import me.model.arsenalWorkshop.explosive.service.ExplosiveService;
import me.model.arsenalWorkshop.explosive.type.ExplosiveThrowMode;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public final class ExplosiveListener implements Listener {
    private final ExplosiveItemData explosiveItemData;
    private final ExplosiveService explosiveService;

    public ExplosiveListener(ExplosiveItemData explosiveItemData, ExplosiveService explosiveService) {
        this.explosiveItemData = Objects.requireNonNull(explosiveItemData, "explosiveItemData");
        this.explosiveService = Objects.requireNonNull(explosiveService, "explosiveService");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();

        if (!isThrowAction(action)) return;

        ItemStack item = event.getItem();
        if (!explosiveItemData.isExplosive(item)) return;

        event.setCancelled(true);
        event.setUseItemInHand(Event.Result.DENY);

        if (action == Action.LEFT_CLICK_BLOCK || action == Action.RIGHT_CLICK_BLOCK) event.setUseInteractedBlock(Event.Result.DENY);

        ExplosiveThrowMode throwMode = isShortThrow(action) ? ExplosiveThrowMode.SHORT : ExplosiveThrowMode.NORMAL;

        explosiveService.throwExplosive(event.getPlayer(), item, throwMode);
    }

    private boolean isThrowAction(Action action) {
        return action == Action.RIGHT_CLICK_AIR
                || action == Action.RIGHT_CLICK_BLOCK
                || action == Action.LEFT_CLICK_AIR
                || action == Action.LEFT_CLICK_BLOCK;
    }

    private boolean isShortThrow(Action action) {
        return action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
    }
}