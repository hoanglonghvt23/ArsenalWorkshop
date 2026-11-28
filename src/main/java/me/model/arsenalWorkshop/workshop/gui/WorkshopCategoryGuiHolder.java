package me.model.arsenalWorkshop.workshop.gui;

import me.model.arsenalWorkshop.workshop.data.WorkshopCategory;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class WorkshopCategoryGuiHolder implements InventoryHolder {

    private final WorkshopCategory category;
    private final int page;
    private final Map<Integer, WorkshopRecipeTemplate> recipes = new HashMap<>();
    private final Map<Integer, WorkshopCategory> tabs = new HashMap<>();

    private Inventory inventory;

    public WorkshopCategoryGuiHolder(WorkshopCategory category, int page) {
        this.category = Objects.requireNonNull(category, "category");
        this.page = page;
    }

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public WorkshopCategory getCategory() {
        return category;
    }

    public int getPage() {
        return page;
    }

    public void setRecipe(int slot, WorkshopRecipeTemplate recipe) {
        recipes.put(slot, recipe);
    }

    public WorkshopRecipeTemplate getRecipe(int slot) {
        return recipes.get(slot);
    }

    public void setTab(int slot, WorkshopCategory tabCategory) {
        tabs.put(slot, tabCategory);
    }

    public WorkshopCategory getTab(int slot) {
        return tabs.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}