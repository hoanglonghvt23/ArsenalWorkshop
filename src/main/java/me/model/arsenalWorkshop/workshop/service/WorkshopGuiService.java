package me.model.arsenalWorkshop.workshop.service;

import me.model.arsenalWorkshop.item.ArmorTooltipBuilder;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.item.WeaponTooltipBuilder;
import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.item.ExplosiveItemFactory;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.item.MagazineItemFactory;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.registry.WorkshopRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import me.model.arsenalWorkshop.workshop.data.*;
import dev.lone.itemsadder.api.FontImages.FontImageWrapper;
import me.model.arsenalWorkshop.workshop.gui.WorkshopCategoryGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopCraftGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopGuiLayout;
import me.model.arsenalWorkshop.workshop.gui.WorkshopTitleBuilder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopTitleBuilder.Align;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import me.model.arsenalWorkshop.toolskin.ToolSkin;
import me.model.arsenalWorkshop.toolskin.ToolSkinRegistry;
import me.model.arsenalWorkshop.toolskin.ToolSkinService;
import me.model.arsenalWorkshop.workshop.gui.SkinCollectionGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopGuiSlots;
import me.model.arsenalWorkshop.workshop.gui.WorkshopMainGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopSkinGuiHolder;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.function.Function;
import java.util.*;

public final class WorkshopGuiService {
    private final WorkshopRegistry workshopRegistry;
    private final ItemResolver itemResolver;
    private final WeaponItemRegistry weaponItemRegistry;
    private final WorkshopWeaponSkinService weaponSkinService;
    private final MagazineItemFactory magazineItemFactory;
    private final ExplosiveItemFactory explosiveItemFactory;
    private final ArmorTooltipBuilder armorTooltipBuilder;
    private final WeaponRegistry weaponRegistry;
    private final ToolSkinRegistry toolSkinRegistry;
    private final ToolSkinService toolSkinService;
    private final WeaponTooltipBuilder weaponTooltipBuilder;

    private final double glyphExtra;

    private final Map<String, String> itemNameCache = new HashMap<>();
    private final Set<String> warnedImages = new HashSet<>();

    private static final TextColor TITLE_COLOR = TextColor.color(0x84D65A);
    private static final TextColor NAME_COLOR = TextColor.color(0xE6E6E6);
    private static final TextColor MUTED_COLOR = TextColor.color(0x9AA3AB);
    private static final TextColor BAD_COLOR = TextColor.color(0xE0574B);
    private static final TextColor BUTTON_TEXT_COLOR = TextColor.color(0x10210C);

    /** Set once the drone service exists (it is built after the workshop). */
    private Function<String, ItemStack> droneItems;

    public void setDroneItems(Function<String, ItemStack> droneItems) {
        this.droneItems = droneItems;
    }

    public WorkshopGuiService(
            WorkshopRegistry workshopRegistry,
            ItemResolver itemResolver,
            WeaponItemRegistry weaponItemRegistry,
            WorkshopWeaponSkinService weaponSkinService,
            MagazineItemFactory magazineItemFactory,
            ExplosiveItemFactory explosiveItemFactory,
            ArmorTooltipBuilder armorTooltipBuilder,
            WeaponRegistry weaponRegistry,
            ToolSkinRegistry toolSkinRegistry,
            ToolSkinService toolSkinService,
            double glyphExtra,
            me.model.arsenalWorkshop.registry.MagazineRegistry magazineRegistry
    ) {
        this.weaponTooltipBuilder = new WeaponTooltipBuilder(Objects.requireNonNull(magazineRegistry, "magazineRegistry"));
        this.glyphExtra = glyphExtra;
        this.workshopRegistry = Objects.requireNonNull(workshopRegistry, "workshopRegistry");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.weaponItemRegistry = Objects.requireNonNull(weaponItemRegistry, "weaponItemRegistry");
        this.weaponSkinService = Objects.requireNonNull(weaponSkinService, "weaponSkinService");
        this.magazineItemFactory = Objects.requireNonNull(magazineItemFactory, "magazineItemFactory");
        this.explosiveItemFactory = Objects.requireNonNull(explosiveItemFactory, "explosiveItemFactory");
        this.armorTooltipBuilder = Objects.requireNonNull(armorTooltipBuilder, "armorTooltipBuilder");
        this.weaponRegistry = Objects.requireNonNull(weaponRegistry, "weaponRegistry");
        this.toolSkinRegistry = Objects.requireNonNull(toolSkinRegistry, "toolSkinRegistry");
        this.toolSkinService = Objects.requireNonNull(toolSkinService, "toolSkinService");
    }

    public void openMain(Player player) {
        Objects.requireNonNull(player, "player");

        WorkshopMainGuiHolder holder = new WorkshopMainGuiHolder();
        WorkshopTitleBuilder title = newTitle("gui_main");
        title.text("ARSENAL WORKSHOP", 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();
        List<WorkshopCategory> categories = enabledCategories();

        for (WorkshopCategory category : workshopRegistry.categories()) {
            WorkshopCategoryTemplate template = category.getTemplate();
            int slot = template.getSlot();

            if (!template.isEnabled()) {
                // Locked: shown as a barrier, no click handler.
                items.put(slot, createLockedIcon(template.getDisplayName()));
                continue;
            }

            items.put(slot, createCategoryIcon(template));
            holder.setCategory(slot, category);
        }

        // Side panels (decoration + info).
        sideLeft(title, 85, "WELCOME", Align.CENTER, TITLE_COLOR);
        sideLeft(title, 94, player.getName(), Align.CENTER, NAME_COLOR);

        sideRight(title, 40, "SECTIONS", Align.LEFT, TITLE_COLOR);
        int[] tops = {49, 58, 67, 76, 85};
        for (int index = 0; index < Math.min(categories.size(), tops.length); index++) {
            WorkshopCategory category = categories.get(index);
            sideRight(title, tops[index], stripColor(category.getTemplate().getShortName()) + " " + category.enabledRecipeCount(), Align.LEFT, NAME_COLOR);
        }

        items.put(WorkshopGuiLayout.MAIN_CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiLayout.SIZE, title.build());
        holder.bindInventory(inventory);
        items.forEach(inventory::setItem);
        player.openInventory(inventory);
    }

    public void openCategory(Player player, WorkshopCategory category, int page) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(category, "category");

        List<WorkshopRecipeTemplate> recipes = category.getRecipes();

        int maxPage = getMaxPage(recipes.size(), WorkshopGuiLayout.RECIPES_PER_PAGE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        WorkshopCategoryGuiHolder holder = new WorkshopCategoryGuiHolder(category, safePage);
        WorkshopTitleBuilder title = newTitle("gui_recipes");
        title.text(stripColor(category.getTemplate().getDisplayName()).toUpperCase(Locale.ROOT), 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();

        // Tabs: one per enabled category, the current one gets the green underline.
        List<WorkshopCategory> tabs = enabledCategories();
        FontImageWrapper underline = new FontImageWrapper("arsenal:workshop_gui_tab_selected");

        for (int index = 0; index < Math.min(tabs.size(), WorkshopGuiLayout.TAB_COUNT); index++) {
            WorkshopCategory tab = tabs.get(index);
            int slot = WorkshopGuiLayout.TAB_FIRST + index;

            items.put(slot, createCategoryIcon(tab.getTemplate()));
            holder.setTab(slot, tab);

            if (tab == category && underline.exists()) {
                title.glyph(underline, WorkshopGuiLayout.slotX(slot) - 1);
            }
        }

        int startIndex = safePage * WorkshopGuiLayout.RECIPES_PER_PAGE;
        int endIndex = Math.min(startIndex + WorkshopGuiLayout.RECIPES_PER_PAGE, recipes.size());

        for (int index = startIndex; index < endIndex; index++) {
            WorkshopRecipeTemplate recipe = recipes.get(index);
            int slot = WorkshopGuiLayout.itemSlot(index - startIndex);

            if (!recipe.isEnabled()) {
                // Locked: shown as a barrier, no click handler.
                items.put(slot, createLockedIcon(lockedRecipeName(recipe)));
                continue;
            }

            items.put(slot, createRecipeIcon(recipe));
            holder.setRecipe(slot, recipe);
        }

        items.put(WorkshopGuiLayout.BACK, createControlItem(Material.ARROW, "&eBack"));
        items.put(WorkshopGuiLayout.CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        if (safePage > 0) {
            items.put(WorkshopGuiLayout.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        }

        if (safePage < maxPage) {
            items.put(WorkshopGuiLayout.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));
        }

        title.text(String.valueOf(safePage + 1), 76, WorkshopGuiLayout.slotX(WorkshopGuiLayout.PAGE_NUMBER), 16, Align.CENTER, NAME_COLOR);

        sideLeft(title, 40, stripColor(category.getTemplate().getShortName()).toUpperCase(Locale.ROOT), Align.CENTER, TITLE_COLOR);
        sideLeft(title, 58, "Items " + category.enabledRecipeCount(), Align.LEFT, NAME_COLOR);
        sideLeft(title, 67, "Page " + (safePage + 1) + "/" + (maxPage + 1), Align.LEFT, NAME_COLOR);

        String[] help = {"HELP", "Click an", "item to", "craft it.", "Hover for", "its info."};
        int[] helpTops = {40, 49, 58, 67, 76, 85};
        for (int index = 0; index < help.length; index++) {
            sideRight(title, helpTops[index], help[index], Align.LEFT, index == 0 ? TITLE_COLOR : MUTED_COLOR);
        }

        open(player, holder, title, items);
    }

    public void openCraft(Player player, WorkshopCategory category, WorkshopRecipeTemplate recipe, int categoryPage) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(recipe, "recipe");

        WorkshopCraftGuiHolder holder = new WorkshopCraftGuiHolder(category, recipe, categoryPage);

        List<WorkshopIngredient> ingredients = recipe.getIngredients();
        int missing = 0;
        for (WorkshopIngredient ingredient : ingredients) {
            if (countItems(player, ingredient.itemId()) < ingredient.amount()) missing++;
        }
        boolean affordable = missing == 0;

        WorkshopRecipeOutput output = recipe.getOutput();
        ItemStack result = createOutputIcon(output);
        String outputName = resolveOutputName(output, result);

        WorkshopTitleBuilder title = newTitle(affordable ? "gui_craft" : "gui_craft_disabled");
        title.text(outputName.toUpperCase(Locale.ROOT), 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();

        int rows = WorkshopGuiLayout.INGREDIENTS.length;
        for (int index = 0; index < Math.min(ingredients.size(), rows); index++) {
            WorkshopIngredient ingredient = ingredients.get(index);
            int slot = WorkshopGuiLayout.INGREDIENTS[index];
            int have = countItems(player, ingredient.itemId());
            boolean enough = have >= ingredient.amount();

            ItemStack icon = itemResolver.create(ingredient.itemId(), 1);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setLore(List.of(
                        color("&7Need: &f" + ingredient.amount()),
                        color((enough ? "&a" : "&c") + "Have: " + have)
                ));
                icon.setItemMeta(meta);
            }
            items.put(slot, icon);

            String label = ingredient.amount() + "x " + resolveItemName(ingredient.itemId());
            title.text(label, WorkshopGuiLayout.slotY(slot) + 4, WorkshopGuiLayout.slotX(slot) + 21, 51, Align.LEFT, enough ? NAME_COLOR : BAD_COLOR);
        }

        if (ingredients.size() > rows) {
            int slot = WorkshopGuiLayout.INGREDIENTS[rows - 1];
            title.text("+" + (ingredients.size() - rows) + " more", WorkshopGuiLayout.slotY(slot) + 4, WorkshopGuiLayout.slotX(slot) + 21, 51, Align.LEFT, MUTED_COLOR);
        }

        items.put(WorkshopGuiLayout.RESULT, result);
        title.text(outputName, 40, 98, 72, Align.CENTER, NAME_COLOR);

        List<String> stats = buildStats(output);
        int[] statTops = {76, 85, 94};
        for (int index = 0; index < Math.min(stats.size(), statTops.length); index++) {
            title.text(stats.get(index), statTops[index], 98, 72, Align.LEFT, MUTED_COLOR);
        }

        title.text(affordable ? "CRAFT" : "MISSING ITEMS", 112, 44, 88, Align.CENTER, affordable ? BUTTON_TEXT_COLOR : MUTED_COLOR);

        sideLeft(title, 40, "NEEDS", Align.LEFT, TITLE_COLOR);
        sideLeft(title, 49, ingredients.size() + " types", Align.LEFT, NAME_COLOR);
        sideLeft(title, 58, affordable ? "Ready" : "Missing " + missing, Align.LEFT, affordable ? TITLE_COLOR : BAD_COLOR);

        sideRight(title, 40, output.type() == WorkshopOutputType.WEAPON ? "STATS" : "INFO", Align.CENTER, TITLE_COLOR);
        int[] infoTops = {58, 67, 76, 85, 94, 103, 112, 121, 130};
        List<String> info = output.type() == WorkshopOutputType.WEAPON
                ? buildWeaponStats(output.id())
                : new ArrayList<>(List.of("Type " + output.type().name().charAt(0) + output.type().name().substring(1).toLowerCase(Locale.ROOT), "Amount x" + output.amount()));
        for (int index = 0; index < Math.min(info.size(), infoTops.length); index++) {
            sideRight(title, infoTops[index], info.get(index), Align.LEFT, NAME_COLOR);
        }

        items.put(WorkshopGuiLayout.BACK, createControlItem(Material.ARROW, "&eBack"));
        items.put(WorkshopGuiLayout.CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        open(player, holder, title, items);
    }

    public void openSkinSelection(Player player, WorkshopCategory category, WorkshopRecipeTemplate recipe, int categoryPage, int page) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(recipe, "recipe");

        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() != WorkshopOutputType.WEAPON) {
            throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' is not a weapon recipe.");
        }

        List<WeaponItemMapping> skins = new ArrayList<>(weaponSkinService.getAvailableSkins(player, output.id()));

        skins.sort(Comparator.comparing((WeaponItemMapping mapping) -> !mapping.isDefaultSkin()).thenComparing(WeaponItemMapping::getId));

        int maxPage = getMaxPage(skins.size(), WorkshopGuiLayout.RECIPES_PER_PAGE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        WorkshopSkinGuiHolder holder = new WorkshopSkinGuiHolder(category, recipe, categoryPage, safePage);

        WorkshopTitleBuilder title = newTitle("gui_recipes");
        title.text("SELECT SKIN", 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();

        int startIndex = safePage * WorkshopGuiLayout.RECIPES_PER_PAGE;
        int endIndex = Math.min(startIndex + WorkshopGuiLayout.RECIPES_PER_PAGE, skins.size());

        for (int index = startIndex; index < endIndex; index++) {
            WeaponItemMapping mapping = skins.get(index);
            int slot = WorkshopGuiLayout.itemSlot(index - startIndex);

            items.put(slot, createSkinIcon(mapping));
            holder.setSkin(slot, mapping);
        }

        items.put(WorkshopGuiLayout.BACK, createControlItem(Material.ARROW, "&eBack"));
        items.put(WorkshopGuiLayout.CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        if (safePage > 0) {
            items.put(WorkshopGuiLayout.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        }

        if (safePage < maxPage) {
            items.put(WorkshopGuiLayout.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));
        }

        title.text(String.valueOf(safePage + 1), 76, WorkshopGuiLayout.slotX(WorkshopGuiLayout.PAGE_NUMBER), 16, Align.CENTER, NAME_COLOR);

        sideLeft(title, 40, "SKINS", Align.CENTER, TITLE_COLOR);
        sideLeft(title, 58, "Owned " + skins.size(), Align.LEFT, NAME_COLOR);
        sideLeft(title, 67, "Page " + (safePage + 1) + "/" + (maxPage + 1), Align.LEFT, NAME_COLOR);

        sideRight(title, 40, "STATS", Align.CENTER, TITLE_COLOR);
        int[] statTops = {49, 58, 67, 76, 85};
        List<String> stats = buildWeaponStats(output.id());
        for (int index = 0; index < Math.min(stats.size(), statTops.length); index++) {
            sideRight(title, statTops[index], stats.get(index), Align.LEFT, NAME_COLOR);
        }

        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiLayout.SIZE, title.build());
        holder.bindInventory(inventory);
        items.forEach(inventory::setItem);
        player.openInventory(inventory);
    }

    /**
     * View-only list of every unlockable weapon skin at a fixed position: the ones the player owns show the skin,
     * the others a barrier named after the skin. Nothing here can be crafted or taken.
     */
    public void openSkinCollection(Player player, int page) {
        Objects.requireNonNull(player, "player");

        if (!weaponSkinService.isLoaded(player)) {
            player.sendMessage(color("&cYour skin data is still loading, try again in a moment."));
            return;
        }

        List<WeaponItemMapping> skins = weaponSkinService.getCollectionSkins();
        int ownedCount = (int) skins.stream().filter(mapping -> weaponSkinService.isAvailable(player, mapping)).count();

        int maxPage = getMaxPage(skins.size(), WorkshopGuiLayout.RECIPES_PER_PAGE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        SkinCollectionGuiHolder holder = new SkinCollectionGuiHolder(SkinCollectionGuiHolder.Tab.WEAPONS, safePage);
        WorkshopTitleBuilder title = newTitle("gui_recipes");
        title.text("MY SKINS", 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();

        addCollectionTabs(items, title, SkinCollectionGuiHolder.Tab.WEAPONS);

        int startIndex = safePage * WorkshopGuiLayout.RECIPES_PER_PAGE;
        int endIndex = Math.min(startIndex + WorkshopGuiLayout.RECIPES_PER_PAGE, skins.size());

        for (int index = startIndex; index < endIndex; index++) {
            WeaponItemMapping mapping = skins.get(index);

            boolean owned = weaponSkinService.isAvailable(player, mapping);

            items.put(WorkshopGuiLayout.itemSlot(index - startIndex), owned ? createCollectionIcon(mapping) : createLockedIcon(mapping));
        }

        items.put(WorkshopGuiLayout.CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        if (safePage > 0) items.put(WorkshopGuiLayout.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        if (safePage < maxPage) items.put(WorkshopGuiLayout.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));

        title.text(String.valueOf(safePage + 1), 76, WorkshopGuiLayout.slotX(WorkshopGuiLayout.PAGE_NUMBER), 16, Align.CENTER, NAME_COLOR);

        if (skins.isEmpty()) {
            title.text("No skins exist yet", 60, 8, 144, Align.CENTER, MUTED_COLOR);
        }

        sideLeft(title, 40, "SKINS", Align.CENTER, TITLE_COLOR);
        sideLeft(title, 58, "Owned " + ownedCount + "/" + skins.size(), Align.LEFT, NAME_COLOR);
        sideLeft(title, 67, "Page " + (safePage + 1) + "/" + (maxPage + 1), Align.LEFT, NAME_COLOR);

        String[] info = {"INFO", "View only"};
        int[] infoTops = {40, 49, 58, 67, 76, 85, 94};
        for (int index = 0; index < info.length; index++) {
            sideRight(title, infoTops[index], info[index], Align.LEFT, index == 0 ? TITLE_COLOR : MUTED_COLOR);
        }

        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiLayout.SIZE, title.build());
        holder.bindInventory(inventory);
        items.forEach(inventory::setItem);
        player.openInventory(inventory);
    }

    /** Tool skins: owned ones can be clicked to apply them to the vanilla tool in the main hand. */
    public void openToolSkins(Player player, int page) {
        Objects.requireNonNull(player, "player");

        if (!toolSkinService.isLoaded(player)) {
            player.sendMessage(color("&cYour skin data is still loading, try again in a moment."));
            return;
        }

        List<ToolSkin> skins = new ArrayList<>(toolSkinRegistry.values());
        int ownedCount = (int) skins.stream().filter(skin -> toolSkinService.owns(player, skin)).count();

        int maxPage = getMaxPage(skins.size(), WorkshopGuiLayout.RECIPES_PER_PAGE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        SkinCollectionGuiHolder holder = new SkinCollectionGuiHolder(SkinCollectionGuiHolder.Tab.TOOLS, safePage);
        WorkshopTitleBuilder title = newTitle("gui_recipes");
        title.text("MY SKINS", 14, 10, 120, Align.LEFT, TITLE_COLOR);

        Map<Integer, ItemStack> items = new HashMap<>();
        addCollectionTabs(items, title, SkinCollectionGuiHolder.Tab.TOOLS);

        int startIndex = safePage * WorkshopGuiLayout.RECIPES_PER_PAGE;
        int endIndex = Math.min(startIndex + WorkshopGuiLayout.RECIPES_PER_PAGE, skins.size());

        for (int index = startIndex; index < endIndex; index++) {
            ToolSkin skin = skins.get(index);
            int slot = WorkshopGuiLayout.itemSlot(index - startIndex);

            items.put(slot, toolSkinService.owns(player, skin) ? createToolSkinIcon(skin) : createLockedToolIcon(skin));
            holder.setToolSkin(slot, skin);
        }

        items.put(SkinCollectionGuiHolder.REMOVE_SLOT, createControlItem(Material.STRUCTURE_VOID, "&eRemove skin from held tool"));
        items.put(WorkshopGuiLayout.CLOSE, createControlItem(Material.BARRIER, "&cClose"));

        if (safePage > 0) items.put(WorkshopGuiLayout.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        if (safePage < maxPage) items.put(WorkshopGuiLayout.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));

        title.text(String.valueOf(safePage + 1), 76, WorkshopGuiLayout.slotX(WorkshopGuiLayout.PAGE_NUMBER), 16, Align.CENTER, NAME_COLOR);

        if (skins.isEmpty()) title.text("No tool skins exist yet", 60, 8, 144, Align.CENTER, MUTED_COLOR);

        sideLeft(title, 40, "TOOLS", Align.CENTER, TITLE_COLOR);
        sideLeft(title, 58, "Owned " + ownedCount + "/" + skins.size(), Align.LEFT, NAME_COLOR);
        sideLeft(title, 67, "Page " + (safePage + 1) + "/" + (maxPage + 1), Align.LEFT, NAME_COLOR);

        String[] info = {"INFO", "Click to", "apply"};
        int[] infoTops = {40, 49, 58};
        for (int index = 0; index < info.length; index++) {
            sideRight(title, infoTops[index], info[index], Align.LEFT, index == 0 ? TITLE_COLOR : MUTED_COLOR);
        }

        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiLayout.SIZE, title.build());
        holder.bindInventory(inventory);
        items.forEach(inventory::setItem);
        player.openInventory(inventory);
    }

    /** The two tabs of the skin collection; the active one gets the green underline. */
    private void addCollectionTabs(Map<Integer, ItemStack> items, WorkshopTitleBuilder title, SkinCollectionGuiHolder.Tab active) {
        WorkshopCategory weaponCategory = enabledCategories().stream()
                .filter(category -> category.getRecipes().stream().anyMatch(recipe -> recipe.getOutput().type() == WorkshopOutputType.WEAPON))
                .findFirst()
                .orElse(null);

        items.put(SkinCollectionGuiHolder.WEAPON_TAB_SLOT, weaponCategory != null
                ? createCategoryIcon(weaponCategory.getTemplate())
                : createControlItem(Material.IRON_HOE, "&eWeapons"));
        items.put(SkinCollectionGuiHolder.TOOL_TAB_SLOT, createControlItem(Material.IRON_SWORD, "&eTools"));

        FontImageWrapper underline = new FontImageWrapper("arsenal:workshop_gui_tab_selected");
        if (underline.exists()) {
            int slot = active == SkinCollectionGuiHolder.Tab.WEAPONS ? SkinCollectionGuiHolder.WEAPON_TAB_SLOT : SkinCollectionGuiHolder.TOOL_TAB_SLOT;
            title.glyph(underline, WorkshopGuiLayout.slotX(slot) - 1);
        }
    }

    private ItemStack createToolSkinIcon(ToolSkin skin) {
        ItemStack icon = itemResolver.create(skin.itemId(), 1);
        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            meta.setLore(List.of(color("&aOwned"), color("&7Fits: &f" + readableMaterial(skin.material())), "", color("&eClick to apply to the tool in your hand")));
            icon.setItemMeta(meta);
        }

        return icon;
    }

    /** Barrier standing in for a tool skin the player does not own; it keeps the skin's name and says "Not Owned". */
    private ItemStack createLockedToolIcon(ToolSkin skin) {
        ItemStack icon = new ItemStack(Material.BARRIER);
        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            ItemMeta skinMeta = itemResolver.create(skin.itemId(), 1).getItemMeta();
            if (skinMeta != null && skinMeta.hasDisplayName()) meta.displayName(skinMeta.displayName());
            else meta.setDisplayName(color("&f" + resolveItemName(skin.itemId())));

            meta.setLore(List.of(color("&cNot Owned")));
            icon.setItemMeta(meta);
        }

        return icon;
    }

    private String readableMaterial(Material material) {
        StringBuilder builder = new StringBuilder();

        for (String part : material.name().toLowerCase(Locale.ROOT).split("_")) {
            if (!builder.isEmpty()) builder.append(' ');
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }

        return builder.toString();
    }

    /** Barrier standing in for a skin the player does not own; it keeps the skin's name and says "Not Owned". */
    private ItemStack createLockedIcon(WeaponItemMapping mapping) {
        ItemStack icon = new ItemStack(Material.BARRIER);
        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            // Keep the skin's own name (and its colours) from the ItemsAdder item.
            ItemMeta skinMeta = itemResolver.create(mapping.getId(), 1).getItemMeta();
            if (skinMeta != null && skinMeta.hasDisplayName()) meta.displayName(skinMeta.displayName());
            else meta.setDisplayName(color("&f" + resolveItemName(mapping.getId())));

            meta.setLore(List.of(color("&cNot Owned")));
            icon.setItemMeta(meta);
        }

        return icon;
    }

    private ItemStack createCollectionIcon(WeaponItemMapping mapping) {
        ItemStack icon = withWeaponTooltip(itemResolver.create(mapping.getId(), 1), mapping.getWeaponId());

        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
                lore.addAll(meta.getLore());
                lore.add("");
            }
            lore.add(color("&aUnlocked Skin"));
            meta.setLore(lore);
            icon.setItemMeta(meta);
        }

        return icon;
    }

    /** A barrier standing in for a disabled category or recipe. */
    private ItemStack createLockedIcon(String name) {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(color("&c" + stripColor(name) + " &8(Locked)"));
            meta.setLore(List.of(color("&7Not available yet.")));
            item.setItemMeta(meta);
        }

        return item;
    }

    /** Readable name of a disabled recipe's output; its item may not exist, so this never throws. */
    private String lockedRecipeName(WorkshopRecipeTemplate recipe) {
        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() == WorkshopOutputType.ITEM) {
            try {
                return resolveItemName(output.id());
            } catch (RuntimeException ignored) {
            }
        }

        StringBuilder builder = new StringBuilder();
        for (String part : output.id().replace(':', '_').split("_")) {
            if (part.isEmpty()) continue;
            if (!builder.isEmpty()) builder.append(' ');
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase(Locale.ROOT));
        }
        return builder.toString();
    }

    private ItemStack createCategoryIcon(WorkshopCategoryTemplate template) {
        ItemStack icon = itemResolver.create(template.getIconItemId(), 1);

        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(color(template.getDisplayName()));
            List<String> lore = template.getLore().stream().map(this::color).toList();
            meta.setLore(lore);
            icon.setItemMeta(meta);
        }

        return icon;
    }

    private ItemStack createRecipeIcon(WorkshopRecipeTemplate recipe) {
        WorkshopRecipeOutput output = recipe.getOutput();
        ItemStack icon = createOutputIcon(output);

        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
                lore.addAll(meta.getLore());
                lore.add("");
            }
            lore.add(color("&7Ingredients:"));

            for (WorkshopIngredient ingredient : recipe.getIngredients()) {
                lore.add(color("&8- &f" + resolveItemName(ingredient.itemId()) + " &7x" + ingredient.amount()));
            }

            lore.add("");
            lore.add(color("&eClick to craft"));

            meta.setLore(lore);
            icon.setItemMeta(meta);
        }

        return icon;
    }

    private ItemStack createOutputIcon(WorkshopRecipeOutput output) {
        return switch (output.type()) {
            case WEAPON -> {
                WeaponItemMapping defaultSkin = weaponItemRegistry
                        .getDefaultSkin(output.id())
                        .orElseThrow(() -> new IllegalStateException("Weapon '" + output.id() + "' has no default skin."));

                yield withWeaponTooltip(itemResolver.create(defaultSkin.getId(), 1), output.id());
            }

            case MAGAZINE -> magazineItemFactory.create(output.id());
            case EXPLOSIVE -> explosiveItemFactory.create(output.id());
            case ITEM -> armorTooltipBuilder.decorate(itemResolver.create(output.id(), 1));
            case DRONE -> droneItems.apply(output.id());
        };
    }

    private ItemStack createSkinIcon(WeaponItemMapping mapping) {
        ItemStack icon = withWeaponTooltip(itemResolver.create(mapping.getId(), 1), mapping.getWeaponId());

        ItemMeta meta = icon.getItemMeta();

        if (meta != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
                lore.addAll(meta.getLore());
                lore.add("");
            }

            if (mapping.isDefaultSkin()) {
                lore.add(color("&7Default Skin"));
            } else {
                lore.add(color("&aUnlocked Skin"));
            }

            lore.add("");
            lore.add(color("&eClick to craft"));

            meta.setLore(lore);
            icon.setItemMeta(meta);
        }

        return icon;
    }

    /** Adds the weapon stat tooltip to a GUI icon; the icon is never given weapon data, so it cannot be used as a gun. */
    private ItemStack withWeaponTooltip(ItemStack icon, String weaponId) {
        WeaponTemplate weapon = weaponRegistry.get(weaponId);
        ItemMeta meta = icon.getItemMeta();
        if (weapon == null || meta == null) return icon;

        List<String> lore = new ArrayList<>();
        if (meta.hasLore() && meta.getLore() != null) lore.addAll(meta.getLore());
        lore.addAll(weaponTooltipBuilder.build(weapon));
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private static final int LEFT_PANEL_X = -57;
    private static final int RIGHT_PANEL_X = 183;
    private static final int PANEL_WIDTH = 52;

    private void sideLeft(WorkshopTitleBuilder title, int top, String text, Align align, TextColor color) {
        title.text(text, top + 1, LEFT_PANEL_X, PANEL_WIDTH, align, color, true);
    }

    private void sideRight(WorkshopTitleBuilder title, int top, String text, Align align, TextColor color) {
        title.text(text, top + 1, RIGHT_PANEL_X, PANEL_WIDTH, align, color, true);
    }

    private List<String> buildWeaponStats(String weaponId) {
        WeaponTemplate weapon = weaponRegistry.get(weaponId);
        if (weapon == null) return List.of();

        List<String> lines = new ArrayList<>();
        lines.add("Head " + String.format(Locale.ROOT, "%.1f", weapon.getDamage().getHead()));
        lines.add("Body " + String.format(Locale.ROOT, "%.1f", weapon.getDamage().getBody()));
        lines.add("Legs " + String.format(Locale.ROOT, "%.1f", weapon.getDamage().getFeet()));
        lines.add("RPM " + weapon.getFireRateRpm());
        lines.add("Range " + (int) weapon.getRange());
        for (var mode : weapon.getFireModes()) lines.add(mode.name());
        return lines;
    }

    /** Both halves of a background (a glyph cannot be wider than 256 px, so each 304 px image is stored as two). */
    private WorkshopTitleBuilder newTitle(String imageBase) {
        WorkshopTitleBuilder builder = new WorkshopTitleBuilder(glyphExtra);
        FontImageWrapper left = new FontImageWrapper("arsenal:workshop_" + imageBase + "_l");
        FontImageWrapper right = new FontImageWrapper("arsenal:workshop_" + imageBase + "_r");

        if (left.exists() && right.exists()) {
            builder.glyph(left, -64);
            builder.glyph(right, 88);
        } else if (warnedImages.add(imageBase)) {
            Bukkit.getLogger().warning("[ArsenalWorkshop] Workshop GUI font images 'arsenal:workshop_" + imageBase + "_l/_r' do not exist in ItemsAdder.");
        }

        return builder;
    }

    /** Creates the inventory with the finished title (the holder is bound to it) and opens it. */
    private void open(Player player, InventoryHolder holder, WorkshopTitleBuilder title, Map<Integer, ItemStack> items) {
        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiLayout.SIZE, title.build());

        if (holder instanceof WorkshopCategoryGuiHolder categoryHolder) categoryHolder.bindInventory(inventory);
        else if (holder instanceof WorkshopCraftGuiHolder craftHolder) craftHolder.bindInventory(inventory);

        items.forEach(inventory::setItem);
        player.openInventory(inventory);
    }

    private List<WorkshopCategory> enabledCategories() {
        List<WorkshopCategory> categories = new ArrayList<>();
        for (WorkshopCategory category : workshopRegistry.categories()) {
            if (category.getTemplate().isEnabled()) categories.add(category);
        }
        categories.sort(Comparator.comparingInt(category -> category.getTemplate().getSlot()));
        return categories;
    }

    private int countItems(Player player, String itemId) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null || stack.getType().isAir()) continue;
            if (itemResolver.matches(stack, itemId)) total += stack.getAmount();
        }
        return total;
    }

    private String resolveOutputName(WorkshopRecipeOutput output, ItemStack icon) {
        ItemMeta meta = icon.getItemMeta();
        if (meta != null && meta.hasDisplayName()) return stripColor(meta.getDisplayName());
        return resolveItemName(output.id());
    }

    private List<String> buildStats(WorkshopRecipeOutput output) {
        if (output.type() != WorkshopOutputType.WEAPON) {
            return List.of("Amount: x" + output.amount());
        }

        WeaponTemplate weapon = weaponRegistry.get(output.id());
        if (weapon == null) return List.of();

        return List.of(
                "Dmg " + String.format(Locale.ROOT, "%.1f", weapon.getDamage().getBody()),
                "RPM " + weapon.getFireRateRpm(),
                "Range " + (int) weapon.getRange()
        );
    }

    private String stripColor(String value) {
        return ChatColor.stripColor(color(value));
    }

    private ItemStack createControlItem(Material material, String name) {
        ItemStack item = new ItemStack(material);

        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(color(name));
            item.setItemMeta(meta);
        }

        return item;
    }

    private String resolveItemName(String itemId) {
        return itemNameCache.computeIfAbsent(itemId, this::createReadableItemName);
    }

    private String createReadableItemName(String itemId) {
        try {
            ItemStack item = itemResolver.create(itemId, 1);
            ItemMeta meta = item.getItemMeta();

            if (meta != null && meta.hasDisplayName()) return ChatColor.stripColor(meta.getDisplayName());
        } catch (IllegalArgumentException ignored) {
        }

        int separator = itemId.indexOf(':');
        String path = separator >= 0 ? itemId.substring(separator + 1) : itemId;
        String[] parts = path.split("_");
        StringBuilder builder = new StringBuilder();

        for (String part : parts) {
            if (part.isEmpty()) continue;

            if (!builder.isEmpty()) builder.append(' ');

            builder.append(Character.toUpperCase(part.charAt(0)));

            if (part.length() > 1) builder.append(part.substring(1).toLowerCase());
        }

        return builder.toString();
    }

    private int getMaxPage(int itemCount) {
        return getMaxPage(itemCount, WorkshopGuiSlots.CONTENT_SIZE);
    }

    private int getMaxPage(int itemCount, int pageSize) {
        if (itemCount <= 0) return 0;
        return (itemCount - 1) / pageSize;
    }

    private String color(String value) {
        return ChatColor.translateAlternateColorCodes('&', value);
    }
}