package me.model.arsenalWorkshop.utility;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Location;

public final class UtilityListener implements Listener {
    private final UtilityService utility;
    private final ContainerItemService containers;
    private final TrapService traps;

    public UtilityListener(UtilityService utility, ContainerItemService containers, TrapService traps) {
        this.utility = utility;
        this.containers = containers;
        this.traps = traps;
    }

    // No ignoreCancelled: for a click on air Bukkit reports the event as cancelled (no block to use), which would skip every air click.
    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        boolean click = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        if (!click) return;
        ItemStack item = event.getItem();
        Player player = event.getPlayer();

        // Sneak + right click on a trap you look at takes it up (empty hand or not).
        if (player.isSneaking() && traps.tryPickup(player)) {
            event.setCancelled(true);
            return;
        }
        if (item == null) return;

        if (utility.is(item, UtilityItem.FLASHLIGHT)) {
            event.setCancelled(true);
            utility.toggleFlashlight(player);
        } else if (utility.is(item, UtilityItem.RANGE_FINDER)) {
            event.setCancelled(true);
            utility.measure(player);
        } else if (utility.is(item, UtilityItem.FLARE)) {
            event.setCancelled(true);
            String error = utility.throwFlare(player);
            if (error != null) player.sendMessage("§c[Flare] " + error);
        } else if (utility.is(item, UtilityItem.GRAPPLING_HOOK)) {
            event.setCancelled(true);
            String error = utility.useGrapple(player);
            if (error != null) player.sendActionBar(net.kyori.adventure.text.Component.text("§c" + error));
        } else if (traps.isTrapItem(item)) {
            event.setCancelled(true);
            if (action != Action.RIGHT_CLICK_BLOCK) return;
            String error = traps.place(player, event.getClickedBlock(), event.getBlockFace(), item);
            if (error != null) player.sendMessage("§c[Trap] " + error);
        } else if (containers.isBag(item)) {
            event.setCancelled(true);
            containers.open(player);
        }
    }

    @EventHandler
    public void onFlareHit(ProjectileHitEvent event) {
        utility.flareHit(event);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        containers.onDeath(event);
        utility.release(event.getPlayer());
        traps.release(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (containers.isOpen(player)) containers.close(player, player.getOpenInventory().getTopInventory());
        utility.release(player);
        traps.release(player);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        traps.track(event.getEntities());
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        traps.untrack(event.getEntities());
    }
}
