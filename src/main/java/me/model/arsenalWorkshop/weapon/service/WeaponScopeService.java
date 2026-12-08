package me.model.arsenalWorkshop.weapon.service;

import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.weapon.WeaponRuntimeManager;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.ScopeTemplate;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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
    /** Marks the invisible stick that stands in for an empty helmet slot. */
    private static final byte MARK_STICK = 1;
    /** Marks the player's own helmet while the overlay is added to it. */
    private static final byte MARK_WORN_HELMET = 2;

    private final ArsenalWorkshop plugin;
    private final WeaponRuntimeManager runtimeManager;
    private final Map<UUID, PotionEffect> previousSlowness = new HashMap<>();
    private final Set<String> warnedOverlays = new HashSet<>();
    /** Real helmets (AIR when there was none) of players who currently wear the scope helmet. */
    private final Map<UUID, ItemStack> stashedHelmets = new HashMap<>();
    /** The equippable component the worn helmet had before the overlay was added to it (null value: it had none). */
    private final Map<UUID, Equippable> originalEquippables = new HashMap<>();
    /** Marks the scope helmet item. */
    private final NamespacedKey helmetItemKey;
    /** Player PDC copy of the real helmet, so a crash or shutdown while scoped cannot lose it. */
    private final NamespacedKey helmetStashKey;

    public WeaponScopeService(ArsenalWorkshop plugin, WeaponRuntimeManager runtimeManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.runtimeManager = Objects.requireNonNull(runtimeManager, "runtimeManager");
        this.helmetItemKey = new NamespacedKey(plugin, "scope_helmet");
        this.helmetStashKey = new NamespacedKey(plugin, "scope_helmet_stash");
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
        // Slowness is what zooms the view (the client narrows the field of view with the speed attribute). From
        // level 7 on the player cannot move at all; keep zoom_level low (about 4) on weapons that must be walkable.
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
        restoreHelmet(player);

        PotionEffect previousEffect = previousSlowness.remove(player.getUniqueId());
        if (previousEffect != null) player.addPotionEffect(previousEffect);

        if (runtime != null) runtime.setScoped(false);
    }

    /** Zoom and camera overlay for something that is not a held weapon (a vehicle's gun sight). */
    public void zoom(Player player, int zoomLevel, String cameraOverlay) {
        PotionEffect currentSlowness = player.getPotionEffect(PotionEffectType.SLOWNESS);
        if (currentSlowness != null) previousSlowness.put(player.getUniqueId(), currentSlowness);

        player.removePotionEffect(PotionEffectType.SLOWNESS);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, PotionEffect.INFINITE_DURATION,
                Math.max(0, zoomLevel - 1), false, false, false));
        if (cameraOverlay != null) showCameraOverlay(player, cameraOverlay);
    }

    public void unzoom(Player player) {
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        restoreHelmet(player);

        PotionEffect previousEffect = previousSlowness.remove(player.getUniqueId());
        if (previousEffect != null) player.addPotionEffect(previousEffect);
    }

    /** Full-screen font image as a title that never fades; sent again whenever scoping starts. */
    private void showOverlay(Player player, ScopeTemplate scope) {
        if (scope.getCameraOverlay() != null) {
            showCameraOverlay(player, scope.getCameraOverlay());
            return;
        }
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

    /**
     * Gives the player a REAL helmet with the camera overlay, so the server and the client agree on it and nothing
     * overwrites it when a shot rewrites the held weapon. A player who wears a helmet keeps it: the overlay is added
     * to that very item (same item, same ItemsAdder id, so the effects of an ItemsAdder helmet keep working and
     * everyone still sees it). Only a player with an empty head slot gets an invisible stick; the others are then
     * sent the empty slot so they never see it.
     */
    private void showCameraOverlay(Player player, String texture) {
        PlayerInventory inventory = player.getInventory();
        ItemStack current = inventory.getHelmet();
        if (isScopeHelmet(current)) return;

        ItemStack real = current == null ? new ItemStack(Material.AIR) : current.clone();
        stashedHelmets.put(player.getUniqueId(), real);
        player.getPersistentDataContainer().set(helmetStashKey, PersistentDataType.BYTE_ARRAY,
                real.getType().isAir() ? new byte[0] : real.serializeAsBytes());

        if (real.getType().isAir()) {
            inventory.setHelmet(createScopeHelmet(texture));
            showRealHelmetToOthers(player);
            return;
        }

        ItemStack worn = real.clone();
        Equippable original = worn.getData(DataComponentTypes.EQUIPPABLE);
        originalEquippables.put(player.getUniqueId(), original);
        Equippable.Builder builder = original != null ? original.toBuilder() : Equippable.equippable(EquipmentSlot.HEAD);
        worn.setData(DataComponentTypes.EQUIPPABLE, builder.cameraOverlay(Key.key(texture)).build());
        ItemMeta meta = worn.getItemMeta();
        meta.getPersistentDataContainer().set(helmetItemKey, PersistentDataType.BYTE, MARK_WORN_HELMET);
        worn.setItemMeta(meta);
        inventory.setHelmet(worn);
    }

    private ItemStack createScopeHelmet(String texture) {
        ItemStack item = new ItemStack(Material.STICK);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(helmetItemKey, PersistentDataType.BYTE, MARK_STICK);
        item.setItemMeta(meta);
        // Any item on the head is drawn on the player (a floating stick); the vanilla air model draws nothing.
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft:air"));
        item.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD)
                .cameraOverlay(Key.key(texture))
                .build());
        return item;
    }

    /**
     * The server tells everyone who sees the player about the changed helmet at the end of the tick, so the
     * correction is sent one tick later, to everyone who tracks the player.
     */
    private void showRealHelmetToOthers(Player player) {
        UUID id = player.getUniqueId();
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack real = stashedHelmets.get(id);
            if (real == null || !player.isOnline()) return;
            for (Player viewer : player.getTrackedBy()) viewer.sendEquipmentChange(player, EquipmentSlot.HEAD, real);
        });
    }

    /** Called when a player starts being tracked by another one while scoped (so they do not see the scope item). */
    public void showRealHelmetTo(Player viewer, Player scoped) {
        if (!stashedHelmets.containsKey(scoped.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack real = stashedHelmets.get(scoped.getUniqueId());
            if (real != null && real.getType().isAir() && viewer.isOnline() && scoped.isOnline()) viewer.sendEquipmentChange(scoped, EquipmentSlot.HEAD, real);
        });
    }

    private void hideOverlay(Player player, ScopeTemplate scope) {
        if (scope == null) return;
        if (scope.getOverlay() != null) player.clearTitle();
    }

    /** The scope marker of an item (the stick or the player's own helmet carrying the overlay), or null. */
    private Byte markOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(helmetItemKey, PersistentDataType.BYTE);
    }

    /** True for the stick and for the player's own helmet while it carries the overlay. */
    public boolean isScopeHelmet(ItemStack item) {
        return markOf(item) != null;
    }

    private boolean isStick(ItemStack item) {
        Byte mark = markOf(item);
        return mark != null && mark == MARK_STICK;
    }

    /** True while the player wears the scope helmet. */
    public boolean isHelmetActive(Player player) {
        return stashedHelmets.containsKey(player.getUniqueId());
    }

    /** AIR for a scoped player who wears only the stick (it must not count as armor), otherwise null. */
    public ItemStack effectiveHelmet(LivingEntity entity) {
        if (!(entity instanceof Player player)) return null;
        ItemStack real = stashedHelmets.get(player.getUniqueId());
        return real != null && real.getType().isAir() ? real : null;
    }

    /** The real helmet of a scoped player (a copy), or null. */
    public ItemStack stashedHelmet(Player player) {
        ItemStack real = stashedHelmets.get(player.getUniqueId());
        return real == null ? null : real.clone();
    }

    /** Forgets the stashed helmet without giving it back (the caller hands it over, for example on death). */
    public void discardHelmet(Player player) {
        stashedHelmets.remove(player.getUniqueId());
        originalEquippables.remove(player.getUniqueId());
        player.getPersistentDataContainer().remove(helmetStashKey);
    }

    /** Puts the real helmet back and removes the scope helmet. Safe to call for anyone at any time. */
    public void restoreHelmet(Player player) {
        UUID id = player.getUniqueId();
        PersistentDataContainer data = player.getPersistentDataContainer();
        PlayerInventory inventory = player.getInventory();

        ItemStack real = stashedHelmets.remove(id);
        boolean hadOriginal = originalEquippables.containsKey(id);
        Equippable originalEquippable = originalEquippables.remove(id);
        if (real == null) {
            byte[] saved = data.get(helmetStashKey, PersistentDataType.BYTE_ARRAY);
            if (saved != null) real = saved.length == 0 ? new ItemStack(Material.AIR) : ItemStack.deserializeBytes(saved);
        }
        data.remove(helmetStashKey);

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (isStick(inventory.getItem(slot)) && slot != 39) inventory.setItem(slot, null);
        }
        ItemStack current = inventory.getHelmet();
        if (real == null) {
            // No stash: only make sure no stray scope helmet stays on the head.
            if (isStick(current)) inventory.setHelmet(null);
            return;
        }

        boolean realIsAir = real.getType().isAir();
        Byte mark = markOf(current);
        if (!realIsAir && mark != null && mark == MARK_WORN_HELMET) {
            // The player's own helmet: take the overlay off again, keeping whatever happened to it meanwhile (damage).
            if (!hadOriginal) {
                inventory.setHelmet(real); // after a crash the original is all there is
                return;
            }
            ItemStack clean = current.clone();
            ItemMeta meta = clean.getItemMeta();
            meta.getPersistentDataContainer().remove(helmetItemKey);
            clean.setItemMeta(meta);
            if (originalEquippable != null) clean.setData(DataComponentTypes.EQUIPPABLE, originalEquippable);
            else clean.unsetData(DataComponentTypes.EQUIPPABLE);
            inventory.setHelmet(clean);
            return;
        }
        if (isScopeHelmet(current) || current == null || current.getType().isAir()) {
            inventory.setHelmet(realIsAir ? null : real);
        } else if (!realIsAir) {
            // Something else was put on the head meanwhile: give the real helmet back to the inventory or the ground.
            inventory.addItem(real).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    public void clear(Player player) {
        disable(player);
    }

    public void clear() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isHelmetActive(player)) restoreHelmet(player);
        }
        stashedHelmets.clear();
        originalEquippables.clear();
        previousSlowness.clear();
    }
}