package me.model.arsenalWorkshop.workshop.gui;

/**
 * Slot and pixel layout of the workshop GUIs (54-slot chest, backgrounds drawn through the inventory title).
 * Slot index = row * 9 + column. Pixel coordinates are container-relative: slot (c, r) starts at x = 8 + c*18, y = 18 + r*18.
 */
public final class WorkshopGuiLayout {
    public static final int SIZE = 54;

    // Shared header buttons (recipe list and craft screens).
    public static final int BACK = 7;
    public static final int CLOSE = 8;

    // Main menu: eight category tiles. Slots 10, 12, 14, 16, 28 are the slots the category files already use.
    public static final int[] MAIN_TILES = {10, 12, 14, 16, 28, 30, 32, 34};
    public static final int MAIN_CLOSE = 49;

    // Recipe list (also the skin selection screen): an 8 x 4 grid of item slots in rows 2-5, columns 0-7.
    public static final int TAB_FIRST = 9;
    public static final int TAB_COUNT = 9;
    public static final int GRID_COLUMNS = 8;
    public static final int GRID_FIRST_ROW = 2;
    public static final int RECIPES_PER_PAGE = 32;
    public static final int PREVIOUS_PAGE = 26;
    public static final int PAGE_NUMBER = 35;
    public static final int NEXT_PAGE = 44;

    // Craft screen.
    public static final int[] INGREDIENTS = {9, 18, 27, 36};
    public static final int RESULT = 24;
    public static final int CRAFT_FIRST = 47;
    public static final int CRAFT_LAST = 51;

    private WorkshopGuiLayout() {
    }

    /** Inventory slot of the n-th item on a recipe page (0..31), left to right, top to bottom. */
    public static int itemSlot(int index) {
        return (GRID_FIRST_ROW + index / GRID_COLUMNS) * 9 + index % GRID_COLUMNS;
    }

    public static int slotX(int slot) {
        return 8 + (slot % 9) * 18;
    }

    public static int slotY(int slot) {
        return 18 + (slot / 9) * 18;
    }
}
