package me.model.arsenalWorkshop.armor.type;

import me.model.arsenalWorkshop.weapon.type.HitLocation;

/**
 * Armor slot of a bulletproof piece. Each slot has its own file under armor/ and protects the body
 * part a bullet hits. Leggings and feet both protect the lower body, so a low hit is checked against both.
 */
public enum ArmorSlot {
    HELMET(HitLocation.HEAD, "helmet.yml"),
    CHESTPLATE(HitLocation.BODY, "chestplate.yml"),
    LEGGINGS(HitLocation.FEET, "leggings.yml"),
    FEET(HitLocation.FEET, "feet.yml");

    private final HitLocation covers;
    private final String fileName;

    ArmorSlot(HitLocation covers, String fileName) {
        this.covers = covers;
        this.fileName = fileName;
    }

    public HitLocation getCovers() {
        return covers;
    }

    public String getFileName() {
        return fileName;
    }
}
