package me.model.arsenalWorkshop.expedition;

import me.model.arsenalWorkshop.item.ItemResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class ExpeditionListener implements Listener {
    private final ExpeditionService service;
    private final ItemResolver itemResolver;
    private final ExpeditionSettings settings;

    public ExpeditionListener(ExpeditionService service, ItemResolver itemResolver, ExpeditionSettings settings) {
        this.service = service;
        this.itemResolver = itemResolver;
        this.settings = settings;
    }

    // No ignoreCancelled: for a click on air Bukkit reports the event as cancelled (no block to use), which would skip every air click.
    @EventHandler
    public void onRadio(PlayerInteractEvent event) {
        if (event.useItemInHand() == org.bukkit.event.Event.Result.DENY) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || !itemResolver.matches(item, settings.radioItem())) return;

        event.setCancelled(true);
        String error = service.call(event.getPlayer());
        if (error != null) event.getPlayer().sendMessage("§c[Expedition] " + error);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoard(PlayerInteractEntityEvent event) {
        if (!service.isFerry(event.getRightClicked())) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) service.interact(event.getPlayer(), event.getRightClicked());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player && service.holdsRiders(event.getDismounted())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            if (service.isFalling(player.getUniqueId())) event.setCancelled(true);
            return;
        }
        service.noteDamage(player.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        service.restore(player);
        if (settings.starterRadio() && !player.hasPlayedBefore()) {
            player.getInventory().addItem(itemResolver.create(settings.radioItem(), 1))
                    .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            player.sendMessage("§a[Expedition] §fYou got an expedition radio. Right click it outdoors to call a ghast to the frontier and back.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.release(event.getPlayer(), false);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        service.release(event.getPlayer(), true);
    }
}
