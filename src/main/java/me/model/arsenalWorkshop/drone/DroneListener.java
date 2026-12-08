package me.model.arsenalWorkshop.drone;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;
import java.util.UUID;

/** Launches drones and keeps a pilot from doing anything but flying. The hotbar is locked by the vehicle listener. */
public final class DroneListener implements Listener {
    private final DroneService service;
    private final SchedulerManager scheduler;

    public DroneListener(DroneService service, SchedulerManager scheduler) {
        this.service = Objects.requireNonNull(service, "service");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        boolean rightClick = event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK;

        if (service.isFlying(player)) {
            event.setCancelled(true);
            if (rightClick && event.getHand() == EquipmentSlot.HAND) service.activate(player);
            return;
        }

        if (!rightClick || event.getHand() != EquipmentSlot.HAND || !service.isDroneItem(event.getItem())) return;
        event.setCancelled(true); // a head must not be placed or worn
        service.launch(player);
    }

    /** Left clicks arrive as an arm swing, also with an empty hand. */
    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        service.trigger(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (service.isFlying(event.getPlayer())) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) service.activate(event.getPlayer());
        } else if (service.pilotOfBody(event.getRightClicked()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (service.isDroneItem(event.getItemInHand())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        // A pilot punches nothing (grenades they threw before launching still count).
        if (event instanceof EntityDamageByEntityEvent attack && attack.getDamager() instanceof Player attacker && service.isFlying(attacker)
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK && attack.getDamageSource().getDirectEntity() == attacker) {
            event.setCancelled(true);
            return;
        }

        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.KILL || cause == EntityDamageEvent.DamageCause.VOID) return;

        UUID flyer = service.pilotOfDrone(event.getEntity());
        if (flyer != null) {
            event.setCancelled(true);
            switch (cause) {
                case FALL, SUFFOCATION, DROWNING, CRAMMING, FIRE_TICK -> { }
                default -> service.damageDrone(flyer, event.getDamage());
            }
            return;
        }

        UUID owner = service.pilotOfBody(event.getEntity());
        if (owner != null) {
            event.setCancelled(true);
            switch (cause) {
                case SUFFOCATION, CRAMMING, FIRE_TICK -> { }
                default -> service.damageBody(owner, event.getEntity().getUniqueId(), event.getDamage(), event.getDamageSource());
            }
            return;
        }

        if (!(event.getEntity() instanceof Player player) || !service.isFlying(player)) return;
        if (cause == EntityDamageEvent.DamageCause.SUFFOCATION || cause == EntityDamageEvent.DamageCause.FALL
                || cause == EntityDamageEvent.DamageCause.DROWNING) {
            event.setCancelled(true);
        } else if (event.getDamageSource().getCausingEntity() != null || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
            // The hidden pilot sits inside the drone, so a hit on them is a hit on the drone.
            event.setCancelled(true);
            service.damageDrone(player.getUniqueId(), event.getDamage());
        } else {
            // Bleeding, poison and the like hurt for real and break the link.
            scheduler.runSync(() -> service.end(player, DroneService.End.HURT));
        }
    }

    /** Sneak flies down, so it must not get the pilot off; any other dismount ends the flight. */
    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player) || !service.isFlying(player)) return;
        if (!player.getUniqueId().equals(service.pilotOfDrone(event.getDismounted()))) return;
        if (event.isCancellable() && !player.isDead() && player.getCurrentInput().isSneak()) {
            event.setCancelled(true);
            return;
        }
        scheduler.runSync(() -> service.end(player, DroneService.End.RECALL));
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && service.isFlying(player)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && service.isFlying(player)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (service.isFlying(event.getPlayer()) && !event.getPlayer().hasPermission("arsenal.admin")) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeathDrops(PlayerDeathEvent event) {
        if (!event.getKeepInventory()) service.dropGear(event.getPlayer(), event.getDrops());
    }

    /** The vehicle listener swaps the control items in the drops for the real hotbar; this only ends the flight. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        service.end(event.getPlayer(), DroneService.End.SILENT);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        service.end(event.getPlayer(), DroneService.End.SILENT);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        service.hidePilotsFrom(event.getPlayer());
        service.restore(event.getPlayer());
    }
}
