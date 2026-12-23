package me.model.arsenalWorkshop.template.loader;

import me.model.arsenalWorkshop.config.model.WorkshopConfig;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.registry.WeaponRegistry;
import me.model.arsenalWorkshop.registry.WorkshopRegistry;
import me.model.arsenalWorkshop.template.factory.WorkshopCategoryFactory;
import me.model.arsenalWorkshop.template.factory.WorkshopRecipeFactory;
import me.model.arsenalWorkshop.workshop.data.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class WorkshopRecipeLoader {

    private final WorkshopConfig config;
    private final WorkshopRegistry registry;
    private final WorkshopCategoryFactory categoryFactory;
    private final WorkshopRecipeFactory recipeFactory;
    private final WeaponRegistry weaponRegistry;
    private final ItemResolver itemResolver;
    private final MagazineRegistry magazineRegistry;
    private final ExplosiveRegistry explosiveRegistry;
    private final Set<String> droneIds;

    public WorkshopRecipeLoader(
            WorkshopConfig workshopConfig,
            WorkshopRegistry workshopRegistry,
            WorkshopCategoryFactory categoryFactory,
            WorkshopRecipeFactory recipeFactory,
            WeaponRegistry weaponRegistry,
            MagazineRegistry magazineRegistry,
            ExplosiveRegistry explosiveRegistry,
            ItemResolver itemResolver,
            Set<String> droneIds
    ) {
        this.droneIds = Objects.requireNonNull(droneIds, "droneIds");
        this.config = Objects.requireNonNull(workshopConfig, "workshopConfig");
        this.registry = Objects.requireNonNull(workshopRegistry, "workshopRegistry");
        this.categoryFactory = Objects.requireNonNull(categoryFactory, "categoryFactory");
        this.recipeFactory = Objects.requireNonNull(recipeFactory, "recipeFactory");
        this.weaponRegistry = Objects.requireNonNull(weaponRegistry, "weaponRegistry");
        this.magazineRegistry = Objects.requireNonNull(magazineRegistry, "magazineRegistry");
        this.explosiveRegistry = Objects.requireNonNull(explosiveRegistry, "explosiveRegistry");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
    }

    public void load() {
        registry.clear();

        for (YamlConfiguration configuration : config.getConfigurations()) {
            loadConfiguration(configuration);
        }
    }

    private void loadConfiguration(YamlConfiguration configuration) {
        ConfigurationSection categorySection = configuration.getConfigurationSection("category");

        if (categorySection == null) {
            throw new IllegalArgumentException("Workshop configuration is missing the 'category' section.");
        }

        WorkshopCategoryTemplate categoryTemplate = categoryFactory.create(categorySection);

        // A disabled category is kept (without validating its icon or recipes) so the GUI can show it as locked.
        if (!categoryTemplate.isEnabled()) {
            registry.register(new WorkshopCategory(categoryTemplate, List.of()));
            return;
        }

        validateCategory(categoryTemplate);

        ConfigurationSection recipesSection = configuration.getConfigurationSection("recipes");

        if (recipesSection == null) {
            throw new IllegalArgumentException("Workshop category '" + categoryTemplate.getDisplayName() + "' is missing the 'recipes' section.");
        }

        List<WorkshopRecipeTemplate> recipes = new ArrayList<>();

        for (String recipeId : recipesSection.getKeys(false)) {
            ConfigurationSection recipeSection = recipesSection.getConfigurationSection(recipeId);

            if (recipeSection == null) {
                throw new IllegalArgumentException("Invalid recipe section: " + recipeId);
            }

            WorkshopRecipeTemplate recipe = recipeFactory.create(recipeId, recipeSection);

            // A disabled recipe is kept, unvalidated, so the GUI can show it as locked.
            if (recipe.isEnabled()) validateRecipe(recipe);
            recipes.add(recipe);
        }

        registry.register(new WorkshopCategory(categoryTemplate, recipes));
    }

    private void validateCategory(WorkshopCategoryTemplate category) {
        if (!itemResolver.exists(category.getIconItemId())) {
            throw new IllegalArgumentException("Unknown workshop category icon: " + category.getIconItemId());
        }
    }

    private void validateRecipe(WorkshopRecipeTemplate recipe) {
        WorkshopRecipeOutput output = recipe.getOutput();

        switch (output.type()) {
            case WEAPON -> {
                if (!weaponRegistry.contains(output.id())) {
                    throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown weapon: " + output.id());
                }

                if (output.amount() != 1) {
                    throw new IllegalArgumentException("Weapon recipe '" + recipe.getId() + "' must have output amount 1.");
                }
            }

            case MAGAZINE -> {
                if (!magazineRegistry.contains(output.id())) {
                    throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown magazine: " + output.id());
                }

                if (output.amount() != 1) {
                    throw new IllegalArgumentException("Magazine recipe '" + recipe.getId() + "' must have output amount 1.");
                }
            }

            case EXPLOSIVE -> {
                if (!explosiveRegistry.contains(output.id())) {
                    throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown explosive: " + output.id());
                }
            }

            case DRONE -> {
                if (!droneIds.contains(output.id())) {
                    throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown drone: " + output.id());
                }

                if (output.amount() != 1) {
                    throw new IllegalArgumentException("Drone recipe '" + recipe.getId() + "' must have output amount 1.");
                }
            }

            case ITEM -> {
                if (!itemResolver.exists(output.id())) {
                    throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown output item: " + output.id());
                }
            }
        }

        for (WorkshopIngredient ingredient : recipe.getIngredients()) {
            if (!itemResolver.exists(ingredient.itemId())) {
                throw new IllegalArgumentException("Recipe '" + recipe.getId() + "' references unknown ingredient: " + ingredient.itemId());
            }
        }
    }
}