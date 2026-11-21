package me.model.arsenalWorkshop.workshop.data;

import java.util.Objects;

public record WorkshopRecipeOutput(WorkshopOutputType type, String id, int amount) {

    public WorkshopRecipeOutput {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");

        if (id.isBlank()) throw new IllegalArgumentException("Recipe output ID cannot be blank.");
        if (amount < 1) throw new IllegalArgumentException("Recipe output amount must be at least 1.");
    }

    public boolean isWeapon() {
        return type == WorkshopOutputType.WEAPON;
    }
    public boolean isMagazine() {
        return type == WorkshopOutputType.MAGAZINE;
    }
    public boolean isItem() {
        return type == WorkshopOutputType.ITEM;
    }
}