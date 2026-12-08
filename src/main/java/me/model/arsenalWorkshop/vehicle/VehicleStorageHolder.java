package me.model.arsenalWorkshop.vehicle;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import net.kyori.adventure.text.Component;

import java.util.UUID;

/** The chest of one vehicle; the holder is how its inventory events are recognised. */
public final class VehicleStorageHolder implements InventoryHolder {
    private final UUID vehicleId;
    private final Inventory inventory;

    VehicleStorageHolder(UUID vehicleId, int rows, String title) {
        this.vehicleId = vehicleId;
        this.inventory = Bukkit.createInventory(this, rows * 9, Component.text(title));
    }

    public UUID vehicleId() {
        return vehicleId;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
