package me.model.arsenalWorkshop.utility;

/** The utility items; {@code key} is the name under {@code items:} in gameplay/utility.yml. */
public enum UtilityItem {
    FLASHLIGHT("flashlight", "arsenal:flashlight"),
    RANGE_FINDER("range_finder", "arsenal:range_finder"),
    FLARE("flare", "arsenal:flare"),
    GRAPPLING_HOOK("grappling_hook", "arsenal:grappling_hook"),
    BEAR_TRAP("bear_trap", "arsenal:bear_trap"),
    LAND_MINE("land_mine", "arsenal:land_mine"),
    AMMO_POUCH("ammo_pouch", "arsenal:ammo_pouch"),
    BACKPACK("backpack", "arsenal:backpack");

    public final String key;
    public final String defaultId;

    UtilityItem(String key, String defaultId) {
        this.key = key;
        this.defaultId = defaultId;
    }
}
