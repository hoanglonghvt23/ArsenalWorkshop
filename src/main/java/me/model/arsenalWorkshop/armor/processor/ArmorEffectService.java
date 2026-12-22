package me.model.arsenalWorkshop.armor.processor;

import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The potion effects of worn armor (armor/*.yml): {@code effects} scales how long incoming effects last on the wearer
 * (0 = immune, above 1 = longer, e.g. night vision goggles make a flash blind for longer), {@code grant} keeps an effect on
 * the wearer while the piece is worn (refreshed every second, so it ends by itself after the piece is taken off). Every
 * worn piece counts, no full set is needed; the scales of several pieces multiply. Created in enableGameplay,
 * {@link #clear()} in stopGameplay.
 */
public final class ArmorEffectService implements Listener {
    private static final int GRANT_TICKS = 300;     // above 10 s so the client does not flicker night vision

    private final ArmorProcessor armor;
    private final SchedulerManager schedulerManager;
    private final Map<UUID, Set<PotionEffectType>> granted = new HashMap<>();
    private boolean applying;
    private BukkitTask task;

    public ArmorEffectService(ArmorProcessor armor, SchedulerManager schedulerManager) {
        this.armor = armor;
        this.schedulerManager = schedulerManager;
    }

    public void start() {
        if (task == null) task = schedulerManager.runTimer(this::tick, 20L, 20L);
    }

    public void clear() {
        for (Player player : Bukkit.getOnlinePlayers()) removeGranted(player, Set.of());
        granted.clear();
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            List<ArmorTemplate> worn = armor.wornTemplates(player);
            Set<PotionEffectType> now = new HashSet<>();
            for (ArmorTemplate template : worn) {
                for (Map.Entry<PotionEffectType, Integer> grant : template.getGrants().entrySet()) {
                    PotionEffectType type = grant.getKey();
                    now.add(type);
                    PotionEffect current = player.getPotionEffect(type);
                    if (current == null || (current.getDuration() <= GRANT_TICKS && current.getAmplifier() <= grant.getValue())) {
                        applying = true;
                        try {
                            player.addPotionEffect(new PotionEffect(type, GRANT_TICKS, grant.getValue(), false, false, false));
                        } finally {
                            applying = false;
                        }
                    }
                }
            }
            removeGranted(player, now);
            if (!now.isEmpty()) granted.put(player.getUniqueId(), now);
        }
    }

    /** Takes off the granted effects the player no longer has a piece for. */
    private void removeGranted(Player player, Set<PotionEffectType> keep) {
        Set<PotionEffectType> old = granted.remove(player.getUniqueId());
        if (old == null) return;
        for (PotionEffectType type : old) if (!keep.contains(type)) player.removePotionEffect(type);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        if (applying || !(event.getEntity() instanceof Player player)) return;
        if (event.getAction() != EntityPotionEffectEvent.Action.ADDED && event.getAction() != EntityPotionEffectEvent.Action.CHANGED) return;
        PotionEffect incoming = event.getNewEffect();
        if (incoming == null) return;

        double scale = 1.0;
        for (ArmorTemplate template : armor.wornTemplates(player)) scale *= template.getEffectScale().getOrDefault(incoming.getType(), 1.0);
        if (scale == 1.0) return;

        event.setCancelled(true);
        if (scale <= 0.0 || incoming.getDuration() < 0) return;     // immune (an endless effect is not scaled)
        int ticks = Math.max(1, (int) Math.round(incoming.getDuration() * scale));
        applying = true;
        try {
            player.addPotionEffect(new PotionEffect(incoming.getType(), ticks, incoming.getAmplifier(),
                    incoming.isAmbient(), incoming.hasParticles(), incoming.hasIcon()));
        } finally {
            applying = false;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeGranted(event.getPlayer(), Set.of());
    }
}
