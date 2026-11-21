package me.model.arsenalWorkshop.workshop.data;

public enum CraftResult {
    SUCCESS,

    RECIPE_DISABLED,
    WRONG_OUTPUT_TYPE,
    INVALID_OUTPUT,

    SKIN_NOT_FOUND,
    SKIN_NOT_FOR_WEAPON,
    SKIN_NOT_OWNED,
    SKIN_DATA_NOT_LOADED,

    INSUFFICIENT_INGREDIENTS,
    INVENTORY_FULL
}