package me.model.arsenalWorkshop.vehicle;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;
import java.util.UUID;

/** Passes right clicks to the assembly service and interrupts an installation. */
public final class VehicleAssemblyListener implements Listener {
    private final VehicleAssemblyService service;
    private final SchedulerManager scheduler;

    public VehicleAssemblyListener(VehicleAssemblyService service, SchedulerManager scheduler) {
        this.service = Objects.requireNonNull(service, "service");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    // Not ignoreCancelled: air clicks arrive cancelled, and the kit item cancels interactions itself.
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        if (service.use(event.getPlayer())) {
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractFrame(PlayerInteractEntityEvent event) {
        if (!service.isFrame(event.getRightClicked())) return;

        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) service.use(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) service.cancel(player, "you took damage.");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.cancel(event.getPlayer(), null);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        service.cancel(event.getEntity(), null);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (!(entity instanceof Interaction)) continue;
            UUID id = entity.getUniqueId();
            scheduler.runLater(() -> service.load(id), 1L);
        }
    }

    @EventHandler
    public void onRemoved(EntityRemoveFromWorldEvent event) {
        service.onRemoved(event.getEntity());
    }
}
