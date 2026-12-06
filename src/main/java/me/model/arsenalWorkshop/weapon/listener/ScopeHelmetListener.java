package me.model.arsenalWorkshop.weapon.listener;

import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.weapon.service.WeaponScopeService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Keeps the scope helmet safe: it cannot be moved out of the helmet slot, the real
 * helmet is handed back on death, quit and join, and other players are never shown the scope item.
 */
public final class ScopeHelmetListener implements Listener {
    /** Slot index of the helmet in the player inventory. */
    private static final int HELMET_SLOT = 39;

    private final ArsenalWorkshop plugin;
    private final WeaponScopeService scopeService;

    public ScopeHelmetListener(ArsenalWorkshop plugin, WeaponScopeService scopeService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService");
    }

    /** Scoped players may use their inventory, but the scope helmet itself cannot be touched or moved. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !scopeService.isHelmetActive(player)) return;

        boolean helmetSlot = event.getClickedInventory() == player.getInventory() && event.getSlot() == HELMET_SLOT;
        if (helmetSlot
                || scopeService.isScopeHelmet(event.getCurrentItem())
                || scopeService.isScopeHelmet(event.getCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !scopeService.isHelmetActive(player)) return;

        // Raw slot 5 is the helmet slot of the player's own inventory screen.
        if (event.getInventory().getType() == InventoryType.CRAFTING && event.getRawSlots().contains(5)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent event) {
        if (scopeService.isScopeHelmet(event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
        }
    }

    /** The scope helmet never drops; the real helmet drops (or stays with keepInventory) instead. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        event.getDrops().removeIf(scopeService::isScopeHelmet);
        if (!scopeService.isHelmetActive(player)) return;

        ItemStack real = scopeService.stashedHelmet(player);
        if (event.getKeepInventory()) {
            scopeService.disable(player); // puts the real helmet back
            return;
        }
        if (real != null && !real.getType().isAir()) event.getDrops().add(real);
        scopeService.discardHelmet(player);
        scopeService.disable(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        scopeService.disable(event.getPlayer());
    }

    /** After a crash or shutdown while scoped the stash is still in the player's data: give it back. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        scopeService.restoreHelmet(event.getPlayer());
    }

    @EventHandler
    public void onTrack(PlayerTrackEntityEvent event) {
        if (event.getEntity() instanceof Player scoped) scopeService.showRealHelmetTo(event.getPlayer(), scoped);
    }
}
