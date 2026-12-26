package me.model.arsenalWorkshop.workshop.listener;

import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import me.model.arsenalWorkshop.workshop.data.*;
import me.model.arsenalWorkshop.toolskin.ToolSkin;
import me.model.arsenalWorkshop.toolskin.ToolSkinResult;
import me.model.arsenalWorkshop.toolskin.ToolSkinService;
import me.model.arsenalWorkshop.workshop.gui.SkinCollectionGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopCategoryGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopCraftGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopGuiLayout;
import me.model.arsenalWorkshop.workshop.gui.WorkshopGuiSlots;
import me.model.arsenalWorkshop.workshop.gui.WorkshopMainGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopSkinGuiHolder;
import me.model.arsenalWorkshop.workshop.service.WorkshopCraftingService;
import me.model.arsenalWorkshop.workshop.service.WorkshopGuiService;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;

public final class WorkshopGuiListener implements Listener {
    private final WorkshopGuiService guiService;
    private final WorkshopCraftingService craftingService;
    private final ToolSkinService toolSkinService;

    public WorkshopGuiListener(WorkshopGuiService guiService, WorkshopCraftingService craftingService, ToolSkinService toolSkinService) {
        this.guiService = Objects.requireNonNull(guiService, "guiService");
        this.craftingService = Objects.requireNonNull(craftingService, "craftingService");
        this.toolSkinService = Objects.requireNonNull(toolSkinService, "toolSkinService");
    }

    /** Tools with a skin from the time of ItemsAdder lost their look with it. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        for (ItemStack item : event.getPlayer().getInventory()) toolSkinService.refresh(item);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        InventoryHolder holder = topInventory.getHolder();

        if (!isWorkshopGui(holder)) return;

        int rawSlot = event.getRawSlot();
        boolean topClick = rawSlot >= 0 && rawSlot < topInventory.getSize();

        if (!topClick) {
            // Clicks in the player's own inventory are allowed, except ones that would push/pull items into the GUI.
            InventoryAction action = event.getAction();
            if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    || action == InventoryAction.COLLECT_TO_CURSOR
                    || action == InventoryAction.UNKNOWN) {
                event.setCancelled(true);
            }
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (holder instanceof WorkshopMainGuiHolder mainHolder) {
            handleMainClick(player, mainHolder, rawSlot);
            return;
        }

        if (holder instanceof WorkshopCategoryGuiHolder categoryHolder) {
            handleCategoryClick(player, categoryHolder, rawSlot);
            return;
        }

        if (holder instanceof WorkshopCraftGuiHolder craftHolder) {
            handleCraftClick(player, craftHolder, rawSlot);
            return;
        }

        if (holder instanceof WorkshopSkinGuiHolder skinHolder) {
            handleSkinClick(player, skinHolder, rawSlot);
            return;
        }

        if (holder instanceof SkinCollectionGuiHolder collectionHolder) {
            handleCollectionClick(player, collectionHolder, rawSlot);
        }
    }

    /** Weapons tab: view only (tabs, pages and Close). Tools tab: owned skins can be applied to the held tool. */
    private void handleCollectionClick(Player player, SkinCollectionGuiHolder holder, int slot) {
        boolean tools = holder.getTab() == SkinCollectionGuiHolder.Tab.TOOLS;

        if (slot == WorkshopGuiLayout.CLOSE) {
            player.closeInventory();
        } else if (slot == SkinCollectionGuiHolder.WEAPON_TAB_SLOT) {
            if (tools) guiService.openSkinCollection(player, 0);
        } else if (slot == SkinCollectionGuiHolder.TOOL_TAB_SLOT) {
            if (!tools) guiService.openToolSkins(player, 0);
        } else if (slot == WorkshopGuiLayout.PREVIOUS_PAGE) {
            if (holder.getPage() > 0) open(player, tools, holder.getPage() - 1);
        } else if (slot == WorkshopGuiLayout.NEXT_PAGE) {
            open(player, tools, holder.getPage() + 1);
        } else if (tools && slot == SkinCollectionGuiHolder.REMOVE_SLOT) {
            sendToolResult(player, toolSkinService.remove(player));
        } else if (tools) {
            ToolSkin skin = holder.getToolSkin(slot);
            if (skin != null) sendToolResult(player, toolSkinService.apply(player, skin));
        }
    }

    private void open(Player player, boolean tools, int page) {
        if (tools) guiService.openToolSkins(player, page);
        else guiService.openSkinCollection(player, page);
    }

    private void sendToolResult(Player player, ToolSkinResult result) {
        switch (result) {
            case APPLIED -> player.sendMessage(color("&aSkin applied to the tool in your hand."));
            case REMOVED -> player.sendMessage(color("&eSkin removed from the tool in your hand."));
            case NOT_LOADED -> player.sendMessage(color("&cYour skin data is still loading."));
            case NOT_OWNED -> player.sendMessage(color("&cYou have not unlocked this skin."));
            case WRONG_TOOL -> player.sendMessage(color("&cHold the matching tool (for example an iron sword) to use this skin."));
            case NOT_VANILLA -> player.sendMessage(color("&cThis skin can only be applied to a plain vanilla tool."));
            case NO_SKIN -> player.sendMessage(color("&cThe tool in your hand has no skin."));
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();

        if (!isWorkshopGui(holder)) return;

        int topSize = event.getView().getTopInventory().getSize();
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void handleMainClick(Player player, WorkshopMainGuiHolder holder, int slot) {
        if (slot == WorkshopGuiLayout.MAIN_CLOSE) {
            player.closeInventory();
            return;
        }

        WorkshopCategory category = holder.getCategory(slot);
        if (category == null) return;
        guiService.openCategory(player, category, 0);
    }

    private void handleCategoryClick(Player player, WorkshopCategoryGuiHolder holder, int slot) {
        if (slot == WorkshopGuiLayout.BACK) {
            guiService.openMain(player);
            return;
        }

        if (slot == WorkshopGuiLayout.CLOSE) {
            player.closeInventory();
            return;
        }

        WorkshopCategory tab = holder.getTab(slot);
        if (tab != null) {
            if (tab != holder.getCategory()) guiService.openCategory(player, tab, 0);
            return;
        }

        if (slot == WorkshopGuiLayout.PREVIOUS_PAGE) {
            if (holder.getPage() > 0) {
                guiService.openCategory(player, holder.getCategory(), holder.getPage() - 1);
            }

            return;
        }

        if (slot == WorkshopGuiLayout.NEXT_PAGE) {
            guiService.openCategory(player, holder.getCategory(), holder.getPage() + 1);
            return;
        }

        WorkshopRecipeTemplate recipe = holder.getRecipe(slot);
        if (recipe == null) return;

        guiService.openCraft(player, holder.getCategory(), recipe, holder.getPage());
    }

    private void handleCraftClick(Player player, WorkshopCraftGuiHolder holder, int slot) {
        if (slot == WorkshopGuiLayout.BACK) {
            guiService.openCategory(player, holder.getCategory(), holder.getCategoryPage());
            return;
        }

        if (slot == WorkshopGuiLayout.CLOSE) {
            player.closeInventory();
            return;
        }

        if (slot < WorkshopGuiLayout.CRAFT_FIRST || slot > WorkshopGuiLayout.CRAFT_LAST) return;

        WorkshopRecipeTemplate recipe = holder.getRecipe();

        if (recipe.getOutput().type() == WorkshopOutputType.WEAPON) {
            guiService.openSkinSelection(player, holder.getCategory(), recipe, holder.getCategoryPage(), 0);
            return;
        }

        CraftResult result = craftingService.craft(player, recipe);
        sendCraftResult(player, result);
        guiService.openCraft(player, holder.getCategory(), recipe, holder.getCategoryPage());
    }

    private void handleSkinClick(Player player, WorkshopSkinGuiHolder holder, int slot) {
        if (slot == WorkshopGuiLayout.BACK) {
            guiService.openCraft(player, holder.getCategory(), holder.getRecipe(), holder.getCategoryPage());
            return;
        }

        if (slot == WorkshopGuiLayout.CLOSE) {
            player.closeInventory();
            return;
        }

        if (slot == WorkshopGuiLayout.PREVIOUS_PAGE) {
            if (holder.getPage() > 0) {
                guiService.openSkinSelection(player, holder.getCategory(), holder.getRecipe(), holder.getCategoryPage(), holder.getPage() - 1);
            }

            return;
        }

        if (slot == WorkshopGuiLayout.NEXT_PAGE) {
            guiService.openSkinSelection(player, holder.getCategory(), holder.getRecipe(), holder.getCategoryPage(), holder.getPage() + 1);
            return;
        }

        WeaponItemMapping mapping = holder.getSkin(slot);
        if (mapping == null) return;
        CraftResult result = craftingService.craftWeapon(player, holder.getRecipe(), mapping.getId());
        sendCraftResult(player, result);
    }

    private void sendCraftResult(Player player, CraftResult result) {
        switch (result) {
            case SUCCESS -> player.sendMessage(color("&aItem crafted successfully."));
            case INSUFFICIENT_INGREDIENTS -> player.sendMessage(color("&cYou do not have enough ingredients."));
            case INVENTORY_FULL -> player.sendMessage(color("&cYour inventory does not have enough space."));
            case SKIN_NOT_OWNED -> player.sendMessage(color("&cYou have not unlocked this weapon skin."));
            case SKIN_NOT_FOUND -> player.sendMessage(color("&cThis weapon skin no longer exists."));
            case SKIN_NOT_FOR_WEAPON -> player.sendMessage(color("&cThis skin does not belong to this weapon."));
            case SKIN_DATA_NOT_LOADED -> player.sendMessage(color("&cYour weapon skin data is still loading."));
            case RECIPE_DISABLED -> player.sendMessage(color("&cThis recipe is disabled."));
            case WRONG_OUTPUT_TYPE -> player.sendMessage(color("&cThis recipe has an invalid output type."));
            case INVALID_OUTPUT -> player.sendMessage(color("&cThe recipe output could not be created."));
        }
    }

    private boolean isWorkshopGui(InventoryHolder holder) {
        return holder instanceof WorkshopMainGuiHolder || holder instanceof WorkshopCategoryGuiHolder
                || holder instanceof WorkshopCraftGuiHolder || holder instanceof WorkshopSkinGuiHolder
                || holder instanceof SkinCollectionGuiHolder;
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}