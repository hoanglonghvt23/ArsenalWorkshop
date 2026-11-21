package me.model.arsenalWorkshop.database.repository;

import me.model.arsenalWorkshop.player.skin.OwnedWeaponSkin;

import java.util.Objects;

public record SkinInsertResult(OwnedWeaponSkin skin, boolean inserted) {
    public SkinInsertResult {
        Objects.requireNonNull(skin, "skin");
    }
}