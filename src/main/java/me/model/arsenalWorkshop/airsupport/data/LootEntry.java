package me.model.arsenalWorkshop.airsupport.data;

import java.util.Objects;

public record LootEntry(String itemId, int minAmount, int maxAmount) {
    public LootEntry {
        Objects.requireNonNull(itemId, "itemId");

        if (itemId.isBlank()) throw new IllegalArgumentException("itemId must not be blank");
        if (minAmount < 1) throw new IllegalArgumentException("min must be >= 1");
        if (maxAmount < minAmount) throw new IllegalArgumentException("max must be >= min");
    }
}
