package me.model.arsenalWorkshop.player.skin;

import java.time.Instant;
import java.util.Objects;

public record OwnedWeaponSkin(String itemId, Instant acquiredAt) {

    public OwnedWeaponSkin {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(acquiredAt, "acquiredAt");

        if (itemId.isBlank()) throw new IllegalArgumentException("Skin item ID cannot be blank.");
    }
}