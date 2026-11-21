package me.model.arsenalWorkshop.item;

import org.bukkit.inventory.ItemStack;

public interface ItemResolver {

    boolean exists(String itemId);

    ItemStack create(String itemId, int amount);

    boolean matches(ItemStack itemStack, String itemId);
}