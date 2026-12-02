package me.model.arsenalWorkshop.workshop.gui;

import me.model.arsenalWorkshop.toolskin.ToolSkin;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** The skin collection screen: a view-only weapon tab and a tool tab where owned skins can be applied. */
public final class SkinCollectionGuiHolder implements InventoryHolder {
    public enum Tab { WEAPONS, TOOLS }

    public static final int WEAPON_TAB_SLOT = WorkshopGuiLayout.TAB_FIRST;
    public static final int TOOL_TAB_SLOT = WorkshopGuiLayout.TAB_FIRST + 1;
    /** Header slot of the tools tab that removes the skin from the held tool. */
    public static final int REMOVE_SLOT = WorkshopGuiLayout.BACK;

    private final Tab tab;
    private final int page;
    private final Map<Integer, ToolSkin> toolSkins = new HashMap<>();

    private Inventory inventory;

    public SkinCollectionGuiHolder(Tab tab, int page) {
        this.tab = Objects.requireNonNull(tab, "tab");
        this.page = page;
    }

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public Tab getTab() {
        return tab;
    }

    public int getPage() {
        return page;
    }

    public void setToolSkin(int slot, ToolSkin skin) {
        toolSkins.put(slot, skin);
    }

    public ToolSkin getToolSkin(int slot) {
        return toolSkins.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}
