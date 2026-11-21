package me.model.arsenalWorkshop.player.skin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerSkinCache {
    private final Map<UUID, Map<String, OwnedWeaponSkin>> skinsByPlayer = new ConcurrentHashMap<>();

    public void load(UUID playerId, Collection<OwnedWeaponSkin> skins) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(skins, "skins");

        Map<String, OwnedWeaponSkin> loaded = new HashMap<>();

        for (OwnedWeaponSkin skin : skins) {
            loaded.put(skin.itemId(), skin);
        }

        skinsByPlayer.put(playerId, Map.copyOf(loaded));
    }

    public boolean isLoaded(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        return skinsByPlayer.containsKey(playerId);
    }

    public boolean owns(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(itemId, "itemId");

        Map<String, OwnedWeaponSkin> skins = skinsByPlayer.get(playerId);

        return skins != null && skins.containsKey(itemId);
    }

    public Optional<OwnedWeaponSkin> get(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(itemId, "itemId");

        Map<String, OwnedWeaponSkin> skins = skinsByPlayer.get(playerId);

        if (skins == null) return Optional.empty();

        return Optional.ofNullable(skins.get(itemId));
    }

    public Collection<OwnedWeaponSkin> getAll(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        Map<String, OwnedWeaponSkin> skins = skinsByPlayer.get(playerId);

        if (skins == null) return List.of();

        return List.copyOf(skins.values());
    }

    public boolean add(UUID playerId, OwnedWeaponSkin skin) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(skin, "skin");

        if (!skinsByPlayer.containsKey(playerId)) return false;

        skinsByPlayer.computeIfPresent(playerId, (ignored, current) -> {
            Map<String, OwnedWeaponSkin> updated = new HashMap<>(current);
            updated.put(skin.itemId(), skin);

            return Map.copyOf(updated);
        });

        return true;
    }

    public boolean remove(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(itemId, "itemId");

        Map<String, OwnedWeaponSkin> current = skinsByPlayer.get(playerId);

        if (current == null || !current.containsKey(itemId)) return false;

        skinsByPlayer.computeIfPresent(playerId, (ignored, existing) -> {
            Map<String, OwnedWeaponSkin> updated = new HashMap<>(existing);
            updated.remove(itemId);

            return Map.copyOf(updated);
        });

        return true;
    }

    public void unload(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        skinsByPlayer.remove(playerId);
    }

    public void clear() {
        skinsByPlayer.clear();
    }
}