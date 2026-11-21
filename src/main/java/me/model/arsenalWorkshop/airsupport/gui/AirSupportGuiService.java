package me.model.arsenalWorkshop.airsupport.gui;

import me.model.arsenalWorkshop.airsupport.data.AirSupportType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.UUID;

public final class AirSupportGuiService {
    private static final int SIZE = 27;

    public void openConfirm(Player player, AirSupportType type, UUID worldId, int x, int y, int z) {
        AirSupportConfirmHolder holder = new AirSupportConfirmHolder(type, worldId, x, y, z);
        String title = type == AirSupportType.SUPPLY_DROP ? "Confirm Supply Drop" : "Confirm Air Strike";

        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.bindInventory(inventory);

        World world = Bukkit.getWorld(worldId);
        String worldName = world == null ? "unknown" : world.getName();

        inventory.setItem(AirSupportConfirmHolder.CONFIRM_SLOT, button(Material.LIME_CONCRETE, "&aConfirm", List.of("&7Call the " + (type == AirSupportType.SUPPLY_DROP ? "supply drop" : "air strike") + ".", "&7This starts your radio cooldown.")));
        inventory.setItem(AirSupportConfirmHolder.INFO_SLOT, button(Material.PAPER, "&eTarget", List.of("&7World: &f" + worldName, "&7X: &f" + x, "&7Y: &f" + y, "&7Z: &f" + z)));
        inventory.setItem(AirSupportConfirmHolder.CANCEL_SLOT, button(Material.RED_CONCRETE, "&cCancel", List.of("&7Nothing is called and no cooldown starts.")));

        player.openInventory(inventory);
    }

    private ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
        meta.setLore(lore.stream().map(line -> ChatColor.translateAlternateColorCodes('&', line)).toList());
        item.setItemMeta(meta);

        return item;
    }
}
