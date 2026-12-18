package me.model.arsenalWorkshop.vehicle;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.repair.RepairService;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;
import java.util.UUID;

/** Gets players into the seat they click and keeps the service in step with dismounts and removals. */
public final class VehicleListener implements Listener {
    private final VehicleService service;
    private final VehicleHotbar hotbar;
    private final SchedulerManager scheduler;
    private final RepairService repairService;

    public VehicleListener(VehicleService service, VehicleHotbar hotbar, SchedulerManager scheduler, RepairService repairService) {
        this.repairService = Objects.requireNonNull(repairService, "repairService");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.hotbar = Objects.requireNonNull(hotbar, "hotbar");
        this.service = Objects.requireNonNull(service, "service");
    }

    /** Boarding, repairing, the chest and the cannon. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        Entity target = event.getRightClicked();
        if (!service.isVehicle(target)) return;

        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (repairService.isRepairing(event.getPlayer())) return;
        if (!event.getPlayer().isInsideVehicle() && repairService.isVehicleKit(event.getPlayer().getInventory().getItemInMainHand())) {
            repairService.start(event.getPlayer(), service.repairTarget(target.getUniqueId()));
            return;
        }
        if (!event.getPlayer().isInsideVehicle() && service.refuel(event.getPlayer(), target.getUniqueId())) return;
        if (service.hasCannonControl(event.getPlayer())) { // the driver right clicked their own vehicle
            service.activate(event.getPlayer(), true);
            return;
        }

        if (event.getPlayer().isSneaking()) { // sneak + right click: the chest, from outside
            service.openStorage(event.getPlayer(), target.getUniqueId());
            return;
        }

        String error = service.enter(event.getPlayer(), target);
        if (error != null) event.getPlayer().sendMessage(error);
    }

    /** The base is a normal mob underneath: no saddles, leads, name tags or feeding. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (service.isVehicle(event.getRightClicked())) event.setCancelled(true);
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player) || !service.isVehiclePart(event.getDismounted())) return;

        if (event.isCancellable() && service.keepsPilot(player, event.getDismounted())) event.setCancelled(true);
        else service.onDismount(player);
    }

    /** Left clicks arrive as an arm swing. */
    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        service.activate(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (!service.hasCannonControl(event.getPlayer())) return;

        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            service.activate(event.getPlayer(), true);
        }
    }

    // The control hotbar cannot be moved, dropped or swapped.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !hotbar.isActive(player)) return;

        // The driver may use the vehicle chest, as long as the control hotbar is not touched.
        boolean storage = event.getView().getTopInventory().getHolder() instanceof VehicleStorageHolder;
        boolean touchesControls = event.getClickedInventory() == null
                || event.getClickedInventory().equals(player.getInventory()) && event.getSlot() < 9;
        ClickType click = event.getClick();
        if (!storage || touchesControls || click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND
                || click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStorageClick(InventoryClickEvent event) {
        saveLater(event.getView().getTopInventory().getHolder());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStorageDrag(InventoryDragEvent event) {
        saveLater(event.getView().getTopInventory().getHolder());
    }

    @EventHandler
    public void onStorageClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof VehicleStorageHolder holder) service.saveStorage(holder.vehicleId());
    }

    private void saveLater(InventoryHolder holder) {
        if (holder instanceof VehicleStorageHolder storage) scheduler.runSync(() -> service.saveStorage(storage.vehicleId()));
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (!(entity instanceof LivingEntity)) continue;
            UUID id = entity.getUniqueId();
            scheduler.runLater(() -> service.load(id), 1L);
        }
    }

    /** A vehicle must not wander through a portal and leave its parts behind. */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        if (service.isVehicle(event.getEntity())) event.setCancelled(true);
    }

    /** Killed from outside (/kill, the void): no mob loot, the chest drops. */
    @EventHandler
    public void onBaseDeath(EntityDeathEvent event) {
        if (!service.isVehicle(event.getEntity())) return;

        event.getDrops().clear();
        event.setDroppedExp(0);
        service.onBaseDied(event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !hotbar.isActive(player)) return;

        int top = event.getView().getTopInventory().getSize();
        boolean storage = event.getView().getTopInventory().getHolder() instanceof VehicleStorageHolder;
        if (!storage || event.getRawSlots().stream().anyMatch(raw -> raw >= top && event.getView().convertSlot(raw) < 9)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (!hotbar.isActive(event.getPlayer())) return;

        event.setCancelled(true);
        service.ignoreNextClick(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (!hotbar.isActive(event.getPlayer())) return;

        event.setCancelled(true);
        service.reload(event.getPlayer());
    }

    /** The slot cannot be changed while looking through the gun sight. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHeld(PlayerItemHeldEvent event) {
        if (service.isSighting(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        if (!event.getKeepInventory()) hotbar.dropOnDeath(event.getPlayer(), event.getDrops());
        service.onDismount(event.getPlayer());
    }

    /** Gives a hotbar back that a crash left stashed. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        hotbar.restore(event.getPlayer());
        service.hideRidersFrom(event.getPlayer());
    }

    /** The base mob never takes damage itself, and protected riders cannot be hurt by attacks. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity victim = event.getEntity();
        EntityDamageEvent.DamageCause cause = event.getCause();

        if (service.isProtectedRider(victim)) {
            switch (cause) {
                case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE, ENTITY_EXPLOSION, BLOCK_EXPLOSION, MAGIC, CUSTOM, THORNS -> event.setCancelled(true);
                default -> { }
            }
            return;
        }

        if (!service.isVehicle(victim) || cause == EntityDamageEvent.DamageCause.VOID || cause == EntityDamageEvent.DamageCause.KILL) return;

        event.setCancelled(true);
        DamageKind kind = switch (cause) {
            case MAGIC -> DamageKind.BULLET; // bullets are dealt as magic damage
            case ENTITY_EXPLOSION, BLOCK_EXPLOSION -> DamageKind.EXPLOSION;
            case FIRE, LAVA -> DamageKind.FLAME;
            case FALL, SUFFOCATION, DROWNING, CRAMMING, FIRE_TICK -> null;
            default -> DamageKind.OTHER;
        };
        if (kind != null) service.damage(victim.getUniqueId(), kind, event.getDamage());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        // Otherwise the server saves the vehicle together with the player and takes it out of the world.
        Entity riding = player.getVehicle();
        if (riding != null && service.isVehiclePart(riding)) service.putOut(player);
        service.onDismount(player);
    }

    @EventHandler
    public void onRemoved(EntityRemoveFromWorldEvent event) {
        if (service.isVehicle(event.getEntity())) service.onBaseRemoved(event.getEntity());
    }
}
