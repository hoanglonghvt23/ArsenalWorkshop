package me.model.arsenalWorkshop.workshop.gui;

import me.model.arsenalWorkshop.workshop.data.WorkshopCategory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class WorkshopMainGuiHolder implements InventoryHolder {
    private final Map<Integer, WorkshopCategory> categories = new HashMap<>();
    private Inventory inventory;

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public void setCategory(int slot, WorkshopCategory category) {
        categories.put(slot, category);
    }

    public WorkshopCategory getCategory(int slot) {
        return categories.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}