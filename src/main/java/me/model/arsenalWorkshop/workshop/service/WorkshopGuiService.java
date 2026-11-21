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
import me.model.arsenalWorkshop.workshop.gui.WorkshopCategoryGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopGuiSlots;
import me.model.arsenalWorkshop.workshop.gui.WorkshopMainGuiHolder;
import me.model.arsenalWorkshop.workshop.gui.WorkshopSkinGuiHolder;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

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
    private final WeaponTooltipBuilder weaponTooltipBuilder = new WeaponTooltipBuilder();

    private final Map<String, String> itemNameCache = new HashMap<>();

    public WorkshopGuiService(
            WorkshopRegistry workshopRegistry,
            ItemResolver itemResolver,
            WeaponItemRegistry weaponItemRegistry,
            WorkshopWeaponSkinService weaponSkinService,
            MagazineItemFactory magazineItemFactory,
            ExplosiveItemFactory explosiveItemFactory,
            ArmorTooltipBuilder armorTooltipBuilder,
            WeaponRegistry weaponRegistry
    ) {
        this.workshopRegistry = Objects.requireNonNull(workshopRegistry, "workshopRegistry");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.weaponItemRegistry = Objects.requireNonNull(weaponItemRegistry, "weaponItemRegistry");
        this.weaponSkinService = Objects.requireNonNull(weaponSkinService, "weaponSkinService");
        this.magazineItemFactory = Objects.requireNonNull(magazineItemFactory, "magazineItemFactory");
        this.explosiveItemFactory = Objects.requireNonNull(explosiveItemFactory, "explosiveItemFactory");
        this.armorTooltipBuilder = Objects.requireNonNull(armorTooltipBuilder, "armorTooltipBuilder");
        this.weaponRegistry = Objects.requireNonNull(weaponRegistry, "weaponRegistry");
    }

    public void openMain(Player player) {
        Objects.requireNonNull(player, "player");

        WorkshopMainGuiHolder holder = new WorkshopMainGuiHolder();
        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiSlots.SIZE, color("&8Arsenal Workshop"));
        holder.bindInventory(inventory);

        for (WorkshopCategory category : workshopRegistry.categories()) {
            WorkshopCategoryTemplate template = category.getTemplate();

            if (!template.isEnabled()) continue;

            int slot = template.getSlot();

            inventory.setItem(slot, createCategoryIcon(template));
            holder.setCategory(slot, category);
        }

        player.openInventory(inventory);
    }

    public void openCategory(Player player, WorkshopCategory category, int page) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(category, "category");

        List<WorkshopRecipeTemplate> recipes = category.getRecipes();

        int maxPage = getMaxPage(recipes.size());
        int safePage = Math.max(0, Math.min(page, maxPage));

        WorkshopCategoryGuiHolder holder = new WorkshopCategoryGuiHolder(category, safePage);

        String title = "&8Workshop - " + category.getTemplate().getDisplayName();
        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiSlots.SIZE, color(title));

        holder.bindInventory(inventory);

        int startIndex = safePage * WorkshopGuiSlots.CONTENT_SIZE;
        int endIndex = Math.min(startIndex + WorkshopGuiSlots.CONTENT_SIZE, recipes.size());

        int guiSlot = 0;

        for (int index = startIndex; index < endIndex; index++) {
            WorkshopRecipeTemplate recipe = recipes.get(index);

            inventory.setItem(guiSlot, createRecipeIcon(recipe));
            holder.setRecipe(guiSlot, recipe);

            guiSlot++;
        }

        inventory.setItem(WorkshopGuiSlots.BACK, createControlItem(Material.BARRIER, "&cBack"));

        if (safePage > 0) {
            inventory.setItem(WorkshopGuiSlots.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        }

        if (safePage < maxPage) {
            inventory.setItem(WorkshopGuiSlots.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));
        }

        player.openInventory(inventory);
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

        int maxPage = getMaxPage(skins.size());
        int safePage = Math.max(0, Math.min(page, maxPage));

        WorkshopSkinGuiHolder holder = new WorkshopSkinGuiHolder(category, recipe, categoryPage, safePage);
        Inventory inventory = Bukkit.createInventory(holder, WorkshopGuiSlots.SIZE, color("&8Select Weapon Skin"));

        holder.bindInventory(inventory);

        int startIndex = safePage * WorkshopGuiSlots.CONTENT_SIZE;
        int endIndex = Math.min(startIndex + WorkshopGuiSlots.CONTENT_SIZE, skins.size());

        int guiSlot = 0;

        for (int index = startIndex; index < endIndex; index++) {
            WeaponItemMapping mapping = skins.get(index);

            inventory.setItem(guiSlot, createSkinIcon(mapping));
            holder.setSkin(guiSlot, mapping);

            guiSlot++;
        }

        inventory.setItem(WorkshopGuiSlots.BACK, createControlItem(Material.BARRIER, "&cBack"));

        if (safePage > 0) {
            inventory.setItem(WorkshopGuiSlots.PREVIOUS_PAGE, createControlItem(Material.ARROW, "&ePrevious Page"));
        }

        if (safePage < maxPage) {
            inventory.setItem(WorkshopGuiSlots.NEXT_PAGE, createControlItem(Material.ARROW, "&eNext Page"));
        }

        player.openInventory(inventory);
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
        if (itemCount <= 0) return 0;
        return (itemCount - 1) / WorkshopGuiSlots.CONTENT_SIZE;
    }

    private String color(String value) {
        return ChatColor.translateAlternateColorCodes('&', value);
    }
}