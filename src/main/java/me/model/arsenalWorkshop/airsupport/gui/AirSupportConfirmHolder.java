package me.model.arsenalWorkshop.airsupport.gui;

import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;
import java.util.UUID;

public final class AirSupportConfirmHolder implements InventoryHolder {
    public static final int CONFIRM_SLOT = 11;
    public static final int INFO_SLOT = 13;
    public static final int CANCEL_SLOT = 15;

    private final String radioId;
    private final AirSupportType type;
    private final String displayName;
    private final UUID worldId;
    private final int x;
    private final int y;
    private final int z;

    private Inventory inventory;
    private boolean resolved;

    public AirSupportConfirmHolder(String radioId, AirSupportType type, String displayName, UUID worldId, int x, int y, int z) {
        this.radioId = Objects.requireNonNull(radioId, "radioId");
        this.type = Objects.requireNonNull(type, "type");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.worldId = Objects.requireNonNull(worldId, "worldId");
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void bindInventory(Inventory inventory) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
    }

    public String getRadioId() {
        return radioId;
    }

    public AirSupportType getType() {
        return type;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    /** @return true only for the first call, so a double click cannot submit the request twice. */
    public boolean resolve() {
        if (resolved) return false;
        resolved = true;
        return true;
    }

    @Override
    public Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory");
    }
}
