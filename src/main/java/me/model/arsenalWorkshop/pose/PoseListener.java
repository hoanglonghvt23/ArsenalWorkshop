package me.model.arsenalWorkshop.pose;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

import java.util.Objects;

/** Gets a sitting or lying player up on sneak, damage, teleport, death or leaving, and keeps the crawl ceiling in place. */
public final class PoseListener implements Listener {
    private final PoseService service;

    public PoseListener(PoseService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        // Sitting is left by the vanilla dismount (see onDismount); lying has no vehicle, so sneak ends it here.
        if (event.isSneaking() && service.isLying(event.getPlayer())) service.standUp(event.getPlayer());
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player && service.isSitting(player)) service.standUp(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) return;
        Player player = event.getPlayer();
        if (service.isLying(player)) service.moveCeiling(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        // The seat teleport back after standing up is a plugin teleport of a player who is no longer posed.
        if (service.isPosed(event.getPlayer())) service.standUp(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (service.isPosed(event.getPlayer())) service.standUp(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        service.standUp(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.standUp(event.getPlayer());
    }
}
