package me.model.arsenalWorkshop.toolskin;

import org.bukkit.Material;

import java.util.Objects;

/** A tool skin: the ItemsAdder item whose model is copied, and the vanilla material it fits. */
public record ToolSkin(String itemId, Material material) {
    public ToolSkin {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(material, "material");
    }
}
