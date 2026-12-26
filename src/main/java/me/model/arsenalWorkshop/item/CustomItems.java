package me.model.arsenalWorkshop.item;

import com.model.runeloom.Runeloom;
import org.bukkit.inventory.ItemStack;

/** New stacks of the plugin's own items. The configs may leave out the namespace: mag30_762x39mm is arsenal:mag30_762x39mm. */
final class CustomItems {
    private CustomItems() {}

    static ItemStack create(String id) {
        ItemStack item = Runeloom.item(id.contains(":") ? id : "arsenal:" + id);
        if (item == null) throw new IllegalArgumentException("Runeloom item could not be created: " + id);
        return item;
    }
}
