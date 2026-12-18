package me.model.arsenalWorkshop.medical;

import me.model.arsenalWorkshop.weapon.service.GunHitTracker;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/** Uses medical items on right click and causes bleeding (gun and melee hits) and broken legs (falls). */
public final class MedicalListener implements Listener {
    private final MedicalService service;
    private final GunHitTracker gunHitTracker;

    public MedicalListener(MedicalService service, GunHitTracker gunHitTracker) {
        this.service = Objects.requireNonNull(service, "service");
        this.gunHitTracker = Objects.requireNonNull(gunHitTracker, "gunHitTracker");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        MedicalService.Treatment treatment = service.treatmentOf(event.getItem());
        if (treatment == null) return;

        event.setCancelled(true);
        service.startUse(event.getPlayer(), treatment);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (service.isSelfDamage(victim)) return;

        service.cancelUse(victim, "you were hit.");

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                && event.getFinalDamage() >= MedicalService.FRACTURE_FALL_DAMAGE) {
            service.setFracture(victim, true);
        }

        // Gun hits always roll; any other source only from MIN_BLEED_DAMAGE up, so fire, poison and small bumps
        // never cause bleeding. getDamage (raw), not getFinalDamage, so hits soaked up by absorption still count.
        boolean gunHit = gunHitTracker.get(victim.getUniqueId()) != null;
        if (event.getDamage() <= 0 || !gunHit && event.getDamage() < MedicalService.MIN_BLEED_DAMAGE) return;
        double chance = gunHit
                ? MedicalService.BULLET_BLEED_CHANCE
                : MedicalService.OTHER_BLEED_CHANCE;
        if (chance > 0 && ThreadLocalRandom.current().nextDouble() < chance) service.setBleeding(victim, true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Material type = event.getItem().getType();
        if (type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE) {
            service.setBleeding(event.getPlayer(), false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() != GameMode.CREATIVE) return;
        service.setBleeding(event.getPlayer(), false);
        service.setFracture(event.getPlayer(), false);
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        service.cancelUse(event.getPlayer(), "item switched.");
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        service.cure(event.getEntity());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        service.restore(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.forget(event.getPlayer());
    }
}
