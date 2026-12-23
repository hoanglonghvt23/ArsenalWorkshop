package me.model.arsenalWorkshop.registry;

import me.model.arsenalWorkshop.workshop.data.WorkshopCategory;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;

import java.util.*;

public final class WorkshopRegistry {
    private final Map<Integer, WorkshopCategory> categoriesBySlot = new LinkedHashMap<>();
    private final Map<String, WorkshopRecipeTemplate> recipesById = new HashMap<>();

    public void register(WorkshopCategory category) {
        Objects.requireNonNull(category, "category");

        int slot = category.getTemplate().getSlot();

        // A disabled (locked) category never blocks an enabled one that wants the same slot.
        WorkshopCategory existing = categoriesBySlot.get(slot);
        if (existing != null && !category.getTemplate().isEnabled()) return;
        if (existing != null && !existing.getTemplate().isEnabled()) categoriesBySlot.remove(slot);

        if (categoriesBySlot.containsKey(slot)) {
            throw new IllegalArgumentException("Duplicate workshop category slot: " + slot);
        }

        for (WorkshopRecipeTemplate recipe : category.getRecipes()) {
            if (recipesById.containsKey(recipe.getId())) {
                throw new IllegalArgumentException("Duplicate workshop recipe ID: " + recipe.getId());
            }
        }

        categoriesBySlot.put(slot, category);

        for (WorkshopRecipeTemplate recipe : category.getRecipes()) {
            recipesById.put(recipe.getId(), recipe);
        }
    }

    public WorkshopCategory getCategoryBySlot(int slot) {
        return categoriesBySlot.get(slot);
    }

    public WorkshopRecipeTemplate getRecipe(String recipeId) {
        return recipesById.get(recipeId);
    }

    public boolean containsRecipe(String recipeId) {
        return recipesById.containsKey(recipeId);
    }

    public Collection<WorkshopCategory> categories() {
        return Collections.unmodifiableCollection(categoriesBySlot.values());
    }

    public Collection<WorkshopRecipeTemplate> recipes() {
        return Collections.unmodifiableCollection(recipesById.values());
    }

    public int categoryCount() {
        return categoriesBySlot.size();
    }

    public int recipeCount() {
        return recipesById.size();
    }

    public boolean isEmpty() {
        return categoriesBySlot.isEmpty();
    }

    public void clear() {
        categoriesBySlot.clear();
        recipesById.clear();
    }
}