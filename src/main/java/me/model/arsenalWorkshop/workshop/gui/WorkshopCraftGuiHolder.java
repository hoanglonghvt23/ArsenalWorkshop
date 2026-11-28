package me.model.arsenalWorkshop.workshop.gui;

import me.model.arsenalWorkshop.workshop.data.WorkshopCategory;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;

public final class WorkshopCraftGuiHolder implements InventoryHolder {
    private final WorkshopCategory category;
    private final WorkshopRecipeTemplate recipe;
    private final int categoryPage;

    private Inventory inventory;

    public WorkshopCraftGuiHolder(WorkshopCategory category, WorkshopRecipeTemplate recipe, int categoryPage) {
        this.category = Objects.requireNonNull(category, "category");
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.categoryPage = categoryPage;
    }

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public WorkshopCategory getCategory() {
        return category;
    }

    public WorkshopRecipeTemplate getRecipe() {
        return recipe;
    }

    public int getCategoryPage() {
        return categoryPage;
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}
