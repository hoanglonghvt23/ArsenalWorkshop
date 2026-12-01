package me.model.arsenalWorkshop.workshop.service;

import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Objects;

public final class WorkshopWeaponSkinService {
    private final WeaponItemRegistry weaponItemRegistry;
    private final PlayerSkinService playerSkinService;

    public WorkshopWeaponSkinService(WeaponItemRegistry weaponItemRegistry, PlayerSkinService playerSkinService) {
        this.weaponItemRegistry = Objects.requireNonNull(weaponItemRegistry, "weaponItemRegistry");
        this.playerSkinService = Objects.requireNonNull(playerSkinService, "playerSkinService");
    }

    public List<WeaponItemMapping> getAvailableSkins(Player player, String weaponId) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(weaponId, "weaponId");

        return weaponItemRegistry.getByWeaponId(weaponId)
                .stream()
                .filter(mapping -> isAvailable(player, mapping))
                .toList();
    }

    public boolean isLoaded(Player player) {
        return playerSkinService.isLoaded(player.getUniqueId());
    }

    /** Every unlockable (non-default) skin that exists, sorted by weapon then skin id. */
    public List<WeaponItemMapping> getCollectionSkins() {
        return weaponItemRegistry.values()
                .stream()
                .filter(mapping -> !mapping.isDefaultSkin())
                .sorted(java.util.Comparator.comparing(WeaponItemMapping::getWeaponId).thenComparing(WeaponItemMapping::getId))
                .toList();
    }

    public List<WeaponItemMapping> getAllSkins(String weaponId) {
        Objects.requireNonNull(weaponId, "weaponId");

        return weaponItemRegistry.getByWeaponId(weaponId);
    }

    public boolean isAvailable(Player player, WeaponItemMapping mapping) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(mapping, "mapping");

        if (mapping.isDefaultSkin()) return true;
        if (!playerSkinService.isLoaded(player.getUniqueId())) return false;

        return playerSkinService.ownsUnlockedSkin(player.getUniqueId(), mapping.getId());
    }
}