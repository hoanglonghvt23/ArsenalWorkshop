package me.model.arsenalWorkshop.workshop.gui;

import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import me.model.arsenalWorkshop.workshop.data.WorkshopCategory;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class WorkshopSkinGuiHolder implements InventoryHolder {

    private final WorkshopCategory category;
    private final WorkshopRecipeTemplate recipe;
    private final int categoryPage;
    private final int page;

    private final Map<Integer, WeaponItemMapping> skins = new HashMap<>();

    private Inventory inventory;

    public WorkshopSkinGuiHolder(WorkshopCategory category, WorkshopRecipeTemplate recipe, int categoryPage, int page) {
        this.category = Objects.requireNonNull(category, "category");
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.categoryPage = categoryPage;
        this.page = page;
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

    public int getPage() {
        return page;
    }

    public void setSkin(int slot, WeaponItemMapping mapping) {
        skins.put(slot, mapping);
    }

    public WeaponItemMapping getSkin(int slot) {
        return skins.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}