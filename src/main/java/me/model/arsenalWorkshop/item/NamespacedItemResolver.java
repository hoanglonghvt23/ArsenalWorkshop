package me.model.arsenalWorkshop.item;

import com.model.runeloom.Runeloom;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Objects;

public final class NamespacedItemResolver implements ItemResolver {

    private static final String MINECRAFT_NAMESPACE = "minecraft:";

    @Override
    public boolean exists(String itemId) {
        validateItemId(itemId);

        if (isMinecraftItem(itemId)) {
            return resolveMaterial(itemId) != null;
        }

        return Runeloom.exists(itemId);
    }

    @Override
    public ItemStack create(String itemId, int amount) {
        validateItemId(itemId);

        if (amount < 1) throw new IllegalArgumentException("Item amount must be at least 1.");

        if (isMinecraftItem(itemId)) {
            Material material = resolveMaterial(itemId);

            if (material == null) throw new IllegalArgumentException("Unknown Minecraft item: " + itemId);

            return new ItemStack(material, amount);
        }

        ItemStack itemStack = Runeloom.item(itemId, amount);

        if (itemStack == null) throw new IllegalArgumentException("Unknown Runeloom item: " + itemId);

        return itemStack;
    }

    @Override
    public boolean matches(ItemStack itemStack, String itemId) {
        Objects.requireNonNull(itemStack, "itemStack");
        validateItemId(itemId);

        if (itemStack.getType().isAir()) return false;

        if (isMinecraftItem(itemId)) {
            if (Runeloom.idOf(itemStack) != null) return false;

            Material material = resolveMaterial(itemId);

            return material != null && itemStack.getType() == material;
        }

        return Runeloom.is(itemStack, itemId);
    }

    private boolean isMinecraftItem(String itemId) {
        return itemId.startsWith(MINECRAFT_NAMESPACE);
    }

    private Material resolveMaterial(String itemId) {
        if (!isMinecraftItem(itemId)) return null;

        String materialName = itemId.substring(MINECRAFT_NAMESPACE.length());

        if (materialName.isBlank()) return null;

        Material material = Material.matchMaterial(materialName.toUpperCase(Locale.ROOT));

        if (material == null || material.isAir()) return null;

        return material;
    }

    private void validateItemId(String itemId) {
        Objects.requireNonNull(itemId, "itemId");

        if (itemId.isBlank()) throw new IllegalArgumentException("Item ID cannot be blank.");
        if (!itemId.contains(":")) throw new IllegalArgumentException("Item ID must be namespaced: " + itemId);
    }
}