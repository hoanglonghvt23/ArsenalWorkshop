package me.model.arsenalWorkshop.workshop.data;

import java.util.List;
import java.util.Objects;

public final class WorkshopCategory {
    private final WorkshopCategoryTemplate template;
    private final List<WorkshopRecipeTemplate> recipes;

    public WorkshopCategory(WorkshopCategoryTemplate template, List<WorkshopRecipeTemplate> recipes) {
        this.template = Objects.requireNonNull(template, "template");
        this.recipes = List.copyOf(Objects.requireNonNull(recipes, "recipes"));
    }

    public WorkshopCategoryTemplate getTemplate() {
        return template;
    }

    public List<WorkshopRecipeTemplate> getRecipes() {
        return recipes;
    }
}