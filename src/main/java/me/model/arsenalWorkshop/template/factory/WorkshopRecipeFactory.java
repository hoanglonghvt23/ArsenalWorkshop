package me.model.arsenalWorkshop.template.factory;

import me.model.arsenalWorkshop.workshop.data.WorkshopIngredient;
import me.model.arsenalWorkshop.workshop.data.WorkshopOutputType;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeOutput;
import me.model.arsenalWorkshop.workshop.data.WorkshopRecipeTemplate;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class WorkshopRecipeFactory {

    public WorkshopRecipeTemplate create(String recipeId, ConfigurationSection section) {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(section, "section");

        boolean enabled = section.getBoolean("enabled", true);

        ConfigurationSection outputSection = section.getConfigurationSection("output");
        if (outputSection == null) throw new IllegalArgumentException("Recipe '" + recipeId + "' is missing output.");

        WorkshopRecipeOutput output = createOutput(recipeId, outputSection);
        List<WorkshopIngredient> ingredients = createIngredients(recipeId, section);

        return new WorkshopRecipeTemplate(recipeId, enabled, output, ingredients);
    }

    private WorkshopRecipeOutput createOutput(String recipeId, ConfigurationSection section) {
        String weaponId = section.getString("weapon");
        String magazineId = section.getString("magazine");
        String explosiveId = section.getString("explosive");
        String itemId = section.getString("item");

        String droneId = section.getString("drone");
        boolean hasDrone = droneId != null && !droneId.isBlank();

        boolean hasWeapon = weaponId != null && !weaponId.isBlank();
        boolean hasMagazine = magazineId != null && !magazineId.isBlank();
        boolean hasExplosive = explosiveId != null && !explosiveId.isBlank();
        boolean hasItem = itemId != null && !itemId.isBlank();

        int outputTypes = 0;

        if (hasWeapon) outputTypes++;
        if (hasMagazine) outputTypes++;
        if (hasExplosive) outputTypes++;
        if (hasItem) outputTypes++;
        if (hasDrone) outputTypes++;

        if (outputTypes != 1) {
            throw new IllegalArgumentException("Recipe '" + recipeId + "' output must contain exactly one of: weapon, magazine, explosive, item, drone.");
        }

        int amount = section.getInt("amount", 1);

        if (amount <= 0) {
            throw new IllegalArgumentException("Recipe '" + recipeId + "' output amount must be greater than 0.");
        }

        if (hasWeapon) return new WorkshopRecipeOutput(WorkshopOutputType.WEAPON, weaponId, amount);
        if (hasMagazine) return new WorkshopRecipeOutput(WorkshopOutputType.MAGAZINE, magazineId, amount);
        if (hasDrone) return new WorkshopRecipeOutput(WorkshopOutputType.DRONE, droneId, amount);
        if (hasExplosive) return new WorkshopRecipeOutput(WorkshopOutputType.EXPLOSIVE, explosiveId, amount);
        return new WorkshopRecipeOutput(WorkshopOutputType.ITEM, itemId, amount);
    }

    private List<WorkshopIngredient> createIngredients(String recipeId, ConfigurationSection section) {
        List<Map<?, ?>> ingredientMaps = section.getMapList("ingredients");

        if (ingredientMaps.isEmpty()) {
            throw new IllegalArgumentException("Recipe '" + recipeId + "' must contain at least one ingredient.");
        }

        List<WorkshopIngredient> ingredients = new ArrayList<>(ingredientMaps.size());

        for (Map<?, ?> ingredientMap : ingredientMaps) {
            Object itemValue = ingredientMap.get("item");
            Object amountValue = ingredientMap.get("amount");

            if (!(itemValue instanceof String itemId) || itemId.isBlank()) {
                throw new IllegalArgumentException("Recipe '" + recipeId + "' contains an ingredient without a valid item.");
            }

            if (!(amountValue instanceof Number amountNumber)) {
                throw new IllegalArgumentException("Recipe '" + recipeId + "' ingredient '" + itemId + "' has no valid amount.");
            }

            int amount = amountNumber.intValue();

            if (amount <= 0) {
                throw new IllegalArgumentException("Recipe '" + recipeId + "' ingredient '" + itemId + "' amount must be greater than 0.");
            }

            ingredients.add(new WorkshopIngredient(itemId, amount));
        }

        return List.copyOf(ingredients);
    }
}