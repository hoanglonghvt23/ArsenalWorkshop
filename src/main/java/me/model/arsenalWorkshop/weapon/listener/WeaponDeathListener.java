package me.model.arsenalWorkshop.weapon.listener;

import me.model.arsenalWorkshop.weapon.service.GunHitTracker;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Objects;

/**
 * Replaces the vanilla death message of a player killed by a gun. Placeholders in the format are
 * {victim}, {killer} and {weapon}.
 */
public final class WeaponDeathListener implements Listener {
    private final GunHitTracker tracker;
    private final String format;

    public WeaponDeathListener(GunHitTracker tracker, String format) {
        this.tracker = Objects.requireNonNull(tracker, "tracker");
        this.format = Objects.requireNonNull(format, "format");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        GunHitTracker.GunHit hit = tracker.get(victim.getUniqueId());

        if (hit == null) return;

        Player killer = Bukkit.getPlayer(hit.shooterId());
        String killerName = killer != null ? killer.getName() : "?";

        String message = format
                .replace("{victim}", victim.getName())
                .replace("{killer}", killerName)
                .replace("{weapon}", hit.weaponName());

        event.deathMessage(Component.text(message));
    }
}
