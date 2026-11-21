package me.model.arsenalWorkshop.workshop.service;

import me.model.arsenalWorkshop.item.ArmorTooltipBuilder;
import me.model.arsenalWorkshop.item.ExplosiveItemFactory;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.item.MagazineItemFactory;
import me.model.arsenalWorkshop.item.WeaponItemFactory;
import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import me.model.arsenalWorkshop.registry.WeaponItemRegistry;
import me.model.arsenalWorkshop.weapon.data.WeaponItemMapping;
import me.model.arsenalWorkshop.workshop.crafting.WorkshopConsumptionPlan;
import me.model.arsenalWorkshop.workshop.crafting.WorkshopInventoryService;
import me.model.arsenalWorkshop.workshop.data.CraftResult;
import me.model.arsenalWorkshop.workshop.data.WorkshopOutputType;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeOutput;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Optional;

public final class WorkshopCraftingService {

    private final WorkshopInventoryService inventoryService;
    private final ItemResolver itemResolver;

    private final WeaponItemRegistry weaponItemRegistry;
    private final WeaponItemFactory weaponItemFactory;
    private final PlayerSkinService playerSkinService;
    private final MagazineItemFactory magazineItemFactory;
    private final ExplosiveItemFactory explosiveItemFactory;
    private final ArmorTooltipBuilder armorTooltipBuilder;

    public WorkshopCraftingService(
            WorkshopInventoryService inventoryService,
            ItemResolver itemResolver,
            WeaponItemRegistry weaponItemRegistry,
            WeaponItemFactory weaponItemFactory,
            MagazineItemFactory magazineItemFactory,
            ExplosiveItemFactory explosiveItemFactory,
            ArmorTooltipBuilder armorTooltipBuilder,
            PlayerSkinService playerSkinService
    ) {
        this.inventoryService = Objects.requireNonNull(inventoryService, "inventoryService");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.weaponItemRegistry = Objects.requireNonNull(weaponItemRegistry, "weaponItemRegistry");
        this.weaponItemFactory = Objects.requireNonNull(weaponItemFactory, "weaponItemFactory");
        this.magazineItemFactory = Objects.requireNonNull(magazineItemFactory, "magazineItemFactory");
        this.explosiveItemFactory = Objects.requireNonNull(explosiveItemFactory, "explosiveItemFactory");
        this.armorTooltipBuilder = Objects.requireNonNull(armorTooltipBuilder, "armorTooltipBuilder");
        this.playerSkinService = Objects.requireNonNull(playerSkinService, "playerSkinService");
    }

    public CraftResult craftWeapon(Player player, WorkshopRecipeTemplate recipe, String selectedItemId) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(recipe, "recipe");
        Objects.requireNonNull(selectedItemId, "selectedItemId");

        if (!recipe.isEnabled()) return CraftResult.RECIPE_DISABLED;

        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() != WorkshopOutputType.WEAPON) return CraftResult.WRONG_OUTPUT_TYPE;

        WeaponItemMapping mapping = weaponItemRegistry.get(selectedItemId);

        if (mapping == null) return CraftResult.SKIN_NOT_FOUND;
        if (!mapping.getWeaponId().equals(output.id())) return CraftResult.SKIN_NOT_FOR_WEAPON;

        if (!mapping.isDefaultSkin()) {
            if (!playerSkinService.isLoaded(player.getUniqueId())) return CraftResult.SKIN_DATA_NOT_LOADED;
            if (!playerSkinService.ownsUnlockedSkin(player.getUniqueId(), selectedItemId)) return CraftResult.SKIN_NOT_OWNED;
        }

        ItemStack outputItem;

        try {
            outputItem = weaponItemFactory.create(selectedItemId);
        } catch (IllegalArgumentException exception) {
            return CraftResult.INVALID_OUTPUT;
        }

        return completeCraft(player, recipe, outputItem);
    }

    public CraftResult craftMagazine(Player player, WorkshopRecipeTemplate recipe) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(recipe, "recipe");

        if (!recipe.isEnabled()) return CraftResult.RECIPE_DISABLED;

        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() != WorkshopOutputType.MAGAZINE) return CraftResult.WRONG_OUTPUT_TYPE;

        ItemStack outputItem;

        try {
            outputItem = magazineItemFactory.create(output.id());
        } catch (IllegalArgumentException exception) {
            return CraftResult.INVALID_OUTPUT;
        }

        return completeCraft(player, recipe, outputItem);
    }

    public CraftResult craftExplosive(Player player, WorkshopRecipeTemplate recipe) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(recipe, "recipe");

        if (!recipe.isEnabled()) return CraftResult.RECIPE_DISABLED;

        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() != WorkshopOutputType.EXPLOSIVE) return CraftResult.WRONG_OUTPUT_TYPE;

        ItemStack outputItem;

        try {
            outputItem = explosiveItemFactory.create(output.id());
            outputItem.setAmount(output.amount());
        } catch (IllegalArgumentException exception) {
            return CraftResult.INVALID_OUTPUT;
        }

        return completeCraft(player, recipe, outputItem);
    }

    public CraftResult craftItem(Player player, WorkshopRecipeTemplate recipe) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(recipe, "recipe");

        if (!recipe.isEnabled()) return CraftResult.RECIPE_DISABLED;

        WorkshopRecipeOutput output = recipe.getOutput();

        if (output.type() != WorkshopOutputType.ITEM) return CraftResult.WRONG_OUTPUT_TYPE;

        ItemStack outputItem;

        try {
            outputItem = armorTooltipBuilder.decorate(itemResolver.create(output.id(), output.amount()));
        } catch (IllegalArgumentException exception) {
            return CraftResult.INVALID_OUTPUT;
        }

        return completeCraft(player, recipe, outputItem);
    }

    public CraftResult craft(Player player, WorkshopRecipeTemplate recipe) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(recipe, "recipe");

        return switch (recipe.getOutput().type()) {
            case MAGAZINE -> craftMagazine(player, recipe);
            case EXPLOSIVE -> craftExplosive(player, recipe);
            case ITEM -> craftItem(player, recipe);
            case WEAPON -> CraftResult.WRONG_OUTPUT_TYPE;
        };
    }

    private CraftResult completeCraft(Player player, WorkshopRecipeTemplate recipe, ItemStack output) {
        Optional<WorkshopConsumptionPlan> plan = inventoryService.createConsumptionPlan(player, recipe.getIngredients());

        if (plan.isEmpty()) return CraftResult.INSUFFICIENT_INGREDIENTS;
        if (!inventoryService.canFitOutput(player, plan.get(), output)) return CraftResult.INVENTORY_FULL;
        if (!inventoryService.commit(player, plan.get(), output)) return CraftResult.INVENTORY_FULL;

        return CraftResult.SUCCESS;
    }
}