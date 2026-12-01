package me.model.arsenalWorkshop.workshop.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;

/** View-only list of the skins a player owns. Nothing in it can be taken or crafted. */
public final class SkinCollectionGuiHolder implements InventoryHolder {
    private final int page;

    private Inventory inventory;

    public SkinCollectionGuiHolder(int page) {
        this.page = page;
    }

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public int getPage() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}
