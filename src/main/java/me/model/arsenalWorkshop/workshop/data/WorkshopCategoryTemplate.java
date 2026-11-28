package me.model.arsenalWorkshop.workshop.data;

import java.util.List;
import java.util.Objects;

public final class WorkshopCategoryTemplate {

    private final boolean enabled;
    private final String displayName;
    private final String shortName;
    private final String iconItemId;
    private final int slot;
    private final List<String> lore;

    public WorkshopCategoryTemplate(
            boolean enabled,
            String displayName,
            String shortName,
            String iconItemId,
            int slot,
            List<String> lore
    ) {
        this.enabled = enabled;
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.shortName = shortName == null || shortName.isBlank() ? displayName : shortName;
        this.iconItemId = Objects.requireNonNull(iconItemId, "iconItemId");
        this.lore = List.copyOf(Objects.requireNonNull(lore, "lore"));

        if (displayName.isBlank()) throw new IllegalArgumentException("Category display name cannot be blank.");
        if (iconItemId.isBlank()) throw new IllegalArgumentException("Category icon cannot be blank.");
        if (slot < 0 || slot >= 54) throw new IllegalArgumentException("Category slot must be between 0 and 53.");

        this.slot = slot;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Short label shown under the category tile in the workshop GUI. */
    public String getShortName() {
        return shortName;
    }

    public String getIconItemId() {
        return iconItemId;
    }

    public int getSlot() {
        return slot;
    }

    public List<String> getLore() {
        return lore;
    }
}