package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.ReloadTemplate;
import me.model.arsenalWorkshop.weapon.type.ReloadType;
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

    private final WeaponRuntimeManager runtimeManager;
    private final SchedulerManager schedulerManager;

    private final Map<UUID, BukkitTask> hudTasks = new HashMap<>();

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

    private void render(Player player, WeaponRuntime runtime) {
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
        Component weaponName = weaponName(player, runtime);
        ReloadTemplate reload = runtime.getTemplate().getReload();

        if (reload == null) {
            player.sendActionBar(line(weaponName, "--", NamedTextColor.GRAY));
            return;
        }

        switch (reload.getType()) {
            case MAGAZINE -> {
                MagazineRuntime magazine = runtime.getMagazine();

                if (magazine == null) {
                    player.sendActionBar(line(weaponName, "--", NamedTextColor.GRAY));
                    return;
                }

                player.sendActionBar(line(weaponName, String.valueOf(magazine.getCurrentAmmo()), ammoColor(magazine.getCurrentAmmo())));
            }

            case INDIVIDUAL -> player.sendActionBar(line(weaponName, String.valueOf(runtime.getInternalAmmo()), ammoColor(runtime.getInternalAmmo())));
        }
    }
    private void showJammed(Player player, WeaponRuntime runtime) {
        Component weaponName = weaponName(player, runtime);
        player.sendActionBar(line(weaponName, "JAMMED - Press F", NamedTextColor.RED));
    }

    private void showUnjamming(Player player, WeaponRuntime runtime) {
        Component weaponName = weaponName(player, runtime);
        double remainingSeconds = getRemainingUnjamMillis(runtime) / 1000.0;

        player.sendActionBar(line(weaponName, "Fixing jam... " + String.format("%.1fs", remainingSeconds), NamedTextColor.GOLD));
    }

    private void showReload(Player player, WeaponRuntime runtime) {
        Component weaponName = weaponName(player, runtime);
        double remainingSeconds = getRemainingReloadMillis(runtime) / 1000.0;

        ReloadTemplate reload = runtime.getTemplate().getReload();
        String ammo = reload != null && reload.getType() == ReloadType.INDIVIDUAL ? runtime.getInternalAmmo() + " | " : "";

        player.sendActionBar(line(weaponName, ammo + "Reloading... " + String.format("%.1fs", remainingSeconds), NamedTextColor.GOLD));
    }

    /**
     * Bold text with an opaque black shadow so the HUD stays readable on bright (day, snow) and dark (night, cave) backgrounds.
     */
    private Component line(Component weaponName, String value, TextColor valueColor) {
        return Component.text()
                .append(styledName(weaponName))
                .append(styled(" | ", NamedTextColor.GRAY))
                .append(styled(value, valueColor))
                .build();
    }

    /**
     * The held item's display name (the ItemsAdder name, including skin and colors), falling back to the weapon template name.
     */
    private Component weaponName(Player player, WeaponRuntime runtime) {
        Component name = heldName(player, runtime);
        if (!runtime.hasMultipleFireModes()) return name;
        return Component.text().append(name).append(Component.text(" [" + fireModeTag(runtime) + "]", NamedTextColor.GRAY)).build();
    }

    private Component heldName(Player player, WeaponRuntime runtime) {
        ItemMeta meta = player.getInventory().getItemInMainHand().getItemMeta();
        if (meta != null) {
            if (meta.hasDisplayName()) return meta.displayName();
            if (meta.hasItemName()) return meta.itemName();
        }
        return Component.text(runtime.getTemplate().getDisplayName());
    }

    private String fireModeTag(WeaponRuntime runtime) {
        return switch (runtime.getFireMode()) {
            case AUTO -> "AUTO";
            case SEMI_AUTO -> "SEMI";
            case BURST -> "BURST";
        };
    }

    private Component styledName(Component name) {
        return Component.text()
                .color(NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false)
                .shadowColor(ShadowColor.shadowColor(0xFF000000))
                .append(name)
                .build();
    }

    private Component styled(String text, TextColor color) {
        return Component.text(text, color)
                .decoration(TextDecoration.BOLD, true)
                .shadowColor(ShadowColor.shadowColor(0xFF000000));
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