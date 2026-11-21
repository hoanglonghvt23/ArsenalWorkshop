package me.model.arsenalWorkshop.workshop.data;

import java.util.Objects;

public record WorkshopIngredient(String itemId, int amount) {

    public WorkshopIngredient {
        Objects.requireNonNull(itemId, "itemId");

        if (itemId.isBlank()) throw new IllegalArgumentException("Ingredient item ID cannot be blank.");
        if (amount < 1) throw new IllegalArgumentException("Ingredient amount must be at least 1.");
    }
}