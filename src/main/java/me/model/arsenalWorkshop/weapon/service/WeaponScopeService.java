package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.ScopeTemplate;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import dev.lone.itemsadder.api.FontImages.FontImageWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class WeaponScopeService {
    private final WeaponRuntimeManager runtimeManager;
    private final Map<UUID, PotionEffect> previousSlowness = new HashMap<>();
    private final Set<String> warnedOverlays = new HashSet<>();

    public WeaponScopeService(WeaponRuntimeManager runtimeManager) {
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
    }

    public void toggle(Player player) {
        Objects.requireNonNull(player, "player");

        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());
        if (runtime == null) return;

        ScopeTemplate scope = runtime.getTemplate().getScope();
        if (scope == null || !scope.isEnabled()) return;

        if (runtime.isDrawing(System.currentTimeMillis())) return;

        if (runtime.isScoped()) disable(player);
        else enable(player, runtime, scope);
    }

    public void enable(Player player, WeaponRuntime runtime, ScopeTemplate scope) {
        if (runtime.isScoped()) return;

        UUID playerId = player.getUniqueId();

        PotionEffect currentSlowness = player.getPotionEffect(PotionEffectType.SLOWNESS);
        if (currentSlowness != null) previousSlowness.put(playerId, currentSlowness);

        player.removePotionEffect(PotionEffectType.SLOWNESS);
        int amplifier = Math.max(0, scope.getZoomLevel() - 1);
        PotionEffect effect = new PotionEffect(PotionEffectType.SLOWNESS, PotionEffect.INFINITE_DURATION, amplifier, false, false, false);

        player.addPotionEffect(effect);
        runtime.setScoped(true);
        showOverlay(player, scope);
    }

    public void disable(Player player) {
        Objects.requireNonNull(player, "player");

        WeaponRuntime runtime = runtimeManager.get(player.getUniqueId());

        player.removePotionEffect(PotionEffectType.SLOWNESS);
        if (runtime != null && runtime.isScoped()) hideOverlay(player, runtime.getTemplate().getScope());

        PotionEffect previousEffect = previousSlowness.remove(player.getUniqueId());
        if (previousEffect != null) player.addPotionEffect(previousEffect);

        if (runtime != null) runtime.setScoped(false);
    }

    /** Full-screen font image as a title that never fades; sent again whenever scoping starts. */
    private void showOverlay(Player player, ScopeTemplate scope) {
        String overlay = scope.getOverlay();
        if (overlay == null) return;

        FontImageWrapper image = new FontImageWrapper(overlay);
        if (!image.exists()) {
            if (warnedOverlays.add(overlay)) {
                Bukkit.getLogger().warning("[ArsenalWorkshop] Scope overlay font image '" + overlay + "' does not exist in ItemsAdder.");
            }
            return;
        }

        player.showTitle(Title.title(
                // No drop shadow: it draws a second, offset copy of the image (doubled crosshair lines).
                Component.text(image.getString()).shadowColor(ShadowColor.none()),
                Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofHours(1), Duration.ZERO)
        ));
    }

    private void hideOverlay(Player player, ScopeTemplate scope) {
        if (scope == null || scope.getOverlay() == null) return;
        player.clearTitle();
    }

    public void clear(Player player) {
        disable(player);
    }

    public void clear() {
        previousSlowness.clear();
    }
}