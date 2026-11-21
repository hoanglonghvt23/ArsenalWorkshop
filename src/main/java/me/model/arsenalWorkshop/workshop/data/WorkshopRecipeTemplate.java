package me.model.arsenalWorkshop.workshop.data;

import java.util.List;
import java.util.Objects;

public final class WorkshopRecipeTemplate {

    private final String id;
    private final boolean enabled;
    private final WorkshopRecipeOutput output;
    private final List<WorkshopIngredient> ingredients;

    public WorkshopRecipeTemplate(
            String id,
            boolean enabled,
            WorkshopRecipeOutput output,
            List<WorkshopIngredient> ingredients
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.output = Objects.requireNonNull(output, "output");
        this.ingredients = List.copyOf(Objects.requireNonNull(ingredients, "ingredients"));

        if (id.isBlank()) throw new IllegalArgumentException("Recipe ID cannot be blank.");
        if (ingredients.isEmpty()) throw new IllegalArgumentException("Recipe must contain at least one ingredient.");

        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public WorkshopRecipeOutput getOutput() {
        return output;
    }

    public List<WorkshopIngredient> getIngredients() {
        return ingredients;
    }
}