package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.data.WeaponTriggerState;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.weapon.type.FireMode;
import me.model.arsenalWorkshop.weapon.type.FireResult;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public final class WeaponTriggerService {
    private final WeaponRuntimeManager runtimeManager;
    private final WeaponService weaponService;

    private final Map<UUID, WeaponTriggerState> activeTriggers = new HashMap<>();
    private static final long AUTO_TRIGGER_TIMEOUT_MILLIS = 230L;
    /**
     * Minecraft re-sends right-click about every 200 ms while the button stays down. A SEMI_AUTO / BURST trigger
     * must be released between shots, so a click arriving this soon after the previous one is a held button, not a new press.
     */
    private static final long HOLD_REPEAT_GAP_MILLIS = 250L;
    private final Map<UUID, Long> lastPressTimes = new HashMap<>();

    public WeaponTriggerService(WeaponRuntimeManager runtimeManager, WeaponService weaponService) {
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.weaponService = Objects.requireNonNull(weaponService, "weaponService");
    }

    public void press(Player player) {
        Objects.requireNonNull(player, "player");

        UUID playerId = player.getUniqueId();
        WeaponRuntime runtime = runtimeManager.get(playerId);

        if (runtime == null) return;

        FireMode fireMode = runtime.getFireMode();

        long now = System.currentTimeMillis();
        Long previousPress = lastPressTimes.put(playerId, now);
        boolean buttonHeld = previousPress != null && now - previousPress < HOLD_REPEAT_GAP_MILLIS;
        if (buttonHeld && fireMode != FireMode.AUTO) return;

        if (fireMode == FireMode.AUTO) {
            WeaponTriggerState state = activeTriggers.get(playerId);

            if (state != null && state.getRuntime() == runtime && state.getFireMode() == FireMode.AUTO) {
                state.setLastTriggerTime(System.currentTimeMillis());
                state.setTriggerHeld(true);
                return;
            }
        }

        switch (fireMode) {
            case SEMI_AUTO -> fireSingle(player);
            case BURST -> startBurst(player, runtime);
            case AUTO -> startAuto(player, runtime);
        }
    }

    public void release(Player player) {
        Objects.requireNonNull(player, "player");

        UUID playerId = player.getUniqueId();
        WeaponTriggerState state = activeTriggers.get(playerId);

        if (state == null) return;
        if (state.getFireMode() == FireMode.AUTO) activeTriggers.remove(playerId);
    }

    public void stop(Player player) {
        Objects.requireNonNull(player, "player");
        activeTriggers.remove(player.getUniqueId());
        lastPressTimes.remove(player.getUniqueId());
    }

    public void tick() {
        if (activeTriggers.isEmpty()) return;
        long currentTime = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, WeaponTriggerState>> iterator = activeTriggers.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, WeaponTriggerState> entry = iterator.next();
            UUID playerId = entry.getKey();
            WeaponTriggerState state = entry.getValue();
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }
            WeaponRuntime currentRuntime = runtimeManager.get(playerId);
            if (currentRuntime == null || currentRuntime != state.getRuntime()) {
                iterator.remove();
                continue;
            }
            if (currentTime < state.getNextFireTime()) continue;
            switch (state.getFireMode()) {
                case BURST -> processBurst(player, state, iterator, currentTime);
                case AUTO -> processAuto(player, state, iterator, currentTime);
                case SEMI_AUTO -> iterator.remove();
            }
        }
    }

    private void fireSingle(Player player) {
        weaponService.fire(player);
    }

    private void startBurst(Player player, WeaponRuntime runtime) {
        UUID playerId = player.getUniqueId();

        if (activeTriggers.containsKey(playerId)) return;

        WeaponTemplate template = runtime.getTemplate();
        int burstShots = Math.max(1, template.getBurstShots());
        FireResult result = weaponService.fire(player);

        if (result != FireResult.SUCCESS) return;
        if (burstShots <= 1) return;

        long nextFireTime = System.currentTimeMillis() + calculateFireIntervalMillis(template.getFireRateRpm());

        WeaponTriggerState state = new WeaponTriggerState(runtime, FireMode.BURST, burstShots - 1, nextFireTime, false, System.currentTimeMillis());
        activeTriggers.put(playerId, state);
    }

    private void startAuto(Player player, WeaponRuntime runtime) {
        UUID playerId = player.getUniqueId();

        WeaponTemplate template = runtime.getTemplate();
        FireResult result = weaponService.fire(player);

        if (result != FireResult.SUCCESS && result != FireResult.COOLDOWN && result != FireResult.EQUIPPING) return;

        long currentTime = System.currentTimeMillis();
        long nextFireTime = currentTime + calculateFireIntervalMillis(template.getFireRateRpm());

        WeaponTriggerState state = new WeaponTriggerState(runtime, FireMode.AUTO, 0, nextFireTime, false, currentTime);
        activeTriggers.put(playerId, state);
    }

    private void processBurst(Player player, WeaponTriggerState state, Iterator<Map.Entry<UUID, WeaponTriggerState>> iterator, long currentTime) {
        FireResult result = weaponService.fire(player);

        if (result == FireResult.COOLDOWN || result == FireResult.EQUIPPING) return;

        if (result != FireResult.SUCCESS) {
            iterator.remove();
            return;
        }

        int shotsRemaining = state.getBurstShotsRemaining() - 1;
        state.setBurstShotsRemaining(shotsRemaining);

        if (shotsRemaining <= 0) {
            iterator.remove();
            return;
        }

        long interval = calculateFireIntervalMillis(state.getRuntime().getTemplate().getFireRateRpm());
        state.setNextFireTime(currentTime + interval);
    }

    private void processAuto(Player player, WeaponTriggerState state, Iterator<Map.Entry<UUID, WeaponTriggerState>> iterator, long currentTime) {
        // The first click already fired one shot. Keep firing only once a second click proves the button is held,
        // otherwise a single tap would keep shooting until the timeout below expires.
        if (!state.isTriggerHeld()) {
            if (currentTime - state.getLastTriggerTime() > AUTO_TRIGGER_TIMEOUT_MILLIS) iterator.remove();
            return;
        }

        if (currentTime - state.getLastTriggerTime() > AUTO_TRIGGER_TIMEOUT_MILLIS) {
            iterator.remove();
            return;
        }

        FireResult result = weaponService.fire(player);

        if (result == FireResult.COOLDOWN || result == FireResult.EQUIPPING) return;

        if (result != FireResult.SUCCESS) {
            iterator.remove();
            return;
        }

        long interval = calculateFireIntervalMillis(state.getRuntime().getTemplate().getFireRateRpm());
        state.setNextFireTime(currentTime + interval);
    }

    private long calculateFireIntervalMillis(int fireRateRpm) {
        if (fireRateRpm <= 0) return Long.MAX_VALUE;
        return Math.max(1L, Math.round(60000.0 / fireRateRpm));
    }

    public boolean isActive(UUID playerId) {
        return activeTriggers.containsKey(playerId);
    }

    public int getActiveTriggerCount() {
        return activeTriggers.size();
    }

    public void clear() {
        activeTriggers.clear();
        lastPressTimes.clear();
    }
}