package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.ReloadTemplate;
import me.model.arsenalWorkshop.weapon.type.ReloadType;
import me.model.arsenalWorkshop.hud.AmmoHud;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class WeaponHudService {

    private static final long FIRE_MODE_SHOW_MILLIS = 1500L;


    private final WeaponRuntimeManager runtimeManager;
    private final SchedulerManager schedulerManager;

    private final Map<UUID, BukkitTask> hudTasks = new HashMap<>();
    /** Until when (millis) the fire mode is shown instead of the ammo, per player. */
    private final Map<UUID, Long> fireModeUntil = new HashMap<>();

    public WeaponHudService(WeaponRuntimeManager runtimeManager, SchedulerManager schedulerManager) {
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
    }

    public void start(Player player) {
        Objects.requireNonNull(player, "player");
        UUID playerId = player.getUniqueId();
        if (hudTasks.containsKey(playerId)) return;

        BukkitTask task = schedulerManager.runTimer(() -> {
            if (!player.isOnline()) {
                stop(player);
                return;
            }
            WeaponRuntime runtime = runtimeManager.get(playerId);
            if (runtime == null) {
                stop(player);
                return;
            }
            render(player, runtime);
        }, 1L, 2L);

        hudTasks.put(playerId, task);
    }

    public void stop(Player player) {
        Objects.requireNonNull(player, "player");
        fireModeUntil.remove(player.getUniqueId());
        BukkitTask task = hudTasks.remove(player.getUniqueId());
        if (task != null) task.cancel();
        player.sendActionBar(Component.empty());
    }

    public void update(Player player) {
        Objects.requireNonNull(player, "player");
        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());
        if (runtime == null) {
            stop(player);
            return;
        }
        render(player, runtime);
    }

    /** Shows the current fire mode for a moment, then the ammo comes back. */
    public void showFireMode(Player player) {
        Objects.requireNonNull(player, "player");
        fireModeUntil.put(player.getUniqueId(), System.currentTimeMillis() + FIRE_MODE_SHOW_MILLIS);
        update(player);
    }

    private void render(Player player, WeaponRuntime runtime) {
        Long until = fireModeUntil.get(player.getUniqueId());
        if (until != null) {
            if (System.currentTimeMillis() < until) {
                player.sendActionBar(textLine("MODE: " + fireModeName(runtime), NamedTextColor.GREEN));
                return;
            }
            fireModeUntil.remove(player.getUniqueId());
        }

        if (runtime.isUnjamming()) {
            showUnjamming(player, runtime);
            return;
        }

        if (runtime.isJammed()) {
            showJammed(player, runtime);
            return;
        }

        if (runtime.isReloading()) {
            showReload(player, runtime);
            return;
        }

        showAmmo(player, runtime);
    }

    private void showAmmo(Player player, WeaponRuntime runtime) {
        ReloadTemplate reload = runtime.getTemplate().getReload();

        if (reload == null) {
            player.sendActionBar(ammoLine("--", NamedTextColor.GRAY));
            return;
        }

        switch (reload.getType()) {
            case MAGAZINE -> {
                MagazineRuntime magazine = runtime.getMagazine();

                if (magazine == null) {
                    player.sendActionBar(ammoLine("--", NamedTextColor.GRAY));
                    return;
                }

                player.sendActionBar(ammoLine(String.valueOf(magazine.getCurrentAmmo()), ammoColor(magazine.getCurrentAmmo())));
            }

            case INDIVIDUAL -> player.sendActionBar(ammoLine(String.valueOf(runtime.getInternalAmmo()), ammoColor(runtime.getInternalAmmo())));
        }
    }

    private void showJammed(Player player, WeaponRuntime runtime) {
        player.sendActionBar(textLine("JAMMED - Press F", NamedTextColor.RED));
    }

    private void showUnjamming(Player player, WeaponRuntime runtime) {
        double remainingSeconds = getRemainingUnjamMillis(runtime) / 1000.0;
        player.sendActionBar(textLine("Fixing jam... " + String.format("%.1fs", remainingSeconds), NamedTextColor.GOLD));
    }

    private void showReload(Player player, WeaponRuntime runtime) {
        double remainingSeconds = getRemainingReloadMillis(runtime) / 1000.0;

        ReloadTemplate reload = runtime.getTemplate().getReload();
        String ammo = reload != null && reload.getType() == ReloadType.INDIVIDUAL ? runtime.getInternalAmmo() + " | " : "";

        player.sendActionBar(textLine(ammo + "Reloading... " + String.format("%.1fs", remainingSeconds), NamedTextColor.GOLD));
    }

    private Component ammoLine(String value, TextColor color) {
        return AmmoHud.ammoLine(value, color);
    }

    private Component textLine(String text, TextColor color) {
        return AmmoHud.textLine(text, color);
    }

    private String fireModeName(WeaponRuntime runtime) {
        return switch (runtime.getFireMode()) {
            case AUTO -> "AUTO";
            case SEMI_AUTO -> "SEMI-AUTO";
            case BURST -> "BURST";
        };
    }

    private TextColor ammoColor(int ammo) {
        if (ammo <= 0) return NamedTextColor.RED;
        if (ammo <= 3) return NamedTextColor.GOLD;
        return NamedTextColor.YELLOW;
    }

    private long getRemainingReloadMillis(WeaponRuntime runtime) {
        long reloadStartTime = runtime.getReloadStartTime();
        long reloadDurationMillis = runtime.getReloadDurationMillis();

        if (reloadStartTime <= 0L || reloadDurationMillis <= 0L) return 0L;

        long elapsed = System.currentTimeMillis() - reloadStartTime;
        return Math.max(0L, reloadDurationMillis - elapsed);
    }

    private long getRemainingUnjamMillis(WeaponRuntime runtime) {
        long unjamStartTime = runtime.getUnjamStartTime();
        long unjamDurationMillis = runtime.getUnjamDurationMillis();

        if (unjamStartTime <= 0L || unjamDurationMillis <= 0L) return 0L;

        long elapsed = System.currentTimeMillis() - unjamStartTime;
        return Math.max(0L, unjamDurationMillis - elapsed);
    }
}