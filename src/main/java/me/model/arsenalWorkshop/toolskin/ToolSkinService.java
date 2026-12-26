package me.model.arsenalWorkshop.toolskin;

import com.model.runeloom.Runeloom;
import me.model.arsenalWorkshop.ArsenalWorkshop;
import me.model.arsenalWorkshop.item.ItemResolver;
import me.model.arsenalWorkshop.player.skin.PlayerSkinService;
import me.model.arsenalWorkshop.weapon.data.WeaponItemData;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

/**
 * Applies a tool skin to the vanilla tool in the main hand by copying the model components
 * (custom model data / item model) of the skin's ItemsAdder item onto it. The tool itself stays vanilla
 * (stats, durability, enchants); the chosen skin id is kept in its PersistentDataContainer so it survives chests.
 */
public final class ToolSkinService {
    private final ToolSkinRegistry registry;
    private final PlayerSkinService playerSkinService;
    private final ItemResolver itemResolver;
    private final WeaponItemData weaponItemData;
    private final NamespacedKey skinKey;

    public ToolSkinService(ArsenalWorkshop plugin, ToolSkinRegistry registry, PlayerSkinService playerSkinService, ItemResolver itemResolver, WeaponItemData weaponItemData) {
        Objects.requireNonNull(plugin, "plugin");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.playerSkinService = Objects.requireNonNull(playerSkinService, "playerSkinService");
        this.itemResolver = Objects.requireNonNull(itemResolver, "itemResolver");
        this.weaponItemData = Objects.requireNonNull(weaponItemData, "weaponItemData");
        this.skinKey = new NamespacedKey(plugin, "tool_skin");
    }

    public boolean isLoaded(Player player) {
        return playerSkinService.isLoaded(player.getUniqueId());
    }

    public boolean owns(Player player, ToolSkin skin) {
        return isLoaded(player) && playerSkinService.ownsUnlockedSkin(player.getUniqueId(), skin.itemId());
    }

    public ToolSkinResult apply(Player player, ToolSkin skin) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(skin, "skin");

        if (!isLoaded(player)) return ToolSkinResult.NOT_LOADED;
        if (!owns(player, skin)) return ToolSkinResult.NOT_OWNED;

        ItemStack held = player.getInventory().getItemInMainHand();

        if (held.getType() != skin.material()) return ToolSkinResult.WRONG_TOOL;
        if (!isVanilla(held)) return ToolSkinResult.NOT_VANILLA;

        ItemMeta source = itemResolver.create(skin.itemId(), 1).getItemMeta();
        ItemMeta target = held.getItemMeta();
        if (source == null || target == null) return ToolSkinResult.NOT_VANILLA;

        target.setCustomModelDataComponent(source.hasCustomModelDataComponent() ? source.getCustomModelDataComponent() : null);
        target.setItemModel(source.hasItemModel() ? source.getItemModel() : null);
        target.getPersistentDataContainer().set(skinKey, PersistentDataType.STRING, skin.itemId());

        held.setItemMeta(target);
        return ToolSkinResult.APPLIED;
    }

    /** Gives a tool whose skin was applied in the time of ItemsAdder (custom model data) its look back. */
    public void refresh(ItemStack item) {
        ToolSkin skin = skinOf(item);
        if (skin == null || item.getItemMeta().hasItemModel() && !item.getItemMeta().hasCustomModelDataComponent()) return;

        ItemMeta source = itemResolver.create(skin.itemId(), 1).getItemMeta();
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelDataComponent(null);
        meta.setItemModel(source.getItemModel());
        item.setItemMeta(meta);
    }

    /** Removes the skin from the tool in the main hand. */
    public ToolSkinResult remove(Player player) {
        Objects.requireNonNull(player, "player");

        ItemStack held = player.getInventory().getItemInMainHand();
        ItemMeta meta = held.getType().isAir() ? null : held.getItemMeta();

        if (meta == null || !meta.getPersistentDataContainer().has(skinKey, PersistentDataType.STRING)) return ToolSkinResult.NO_SKIN;

        meta.setCustomModelDataComponent(null);
        meta.setItemModel(null);
        meta.getPersistentDataContainer().remove(skinKey);

        held.setItemMeta(meta);
        return ToolSkinResult.REMOVED;
    }

    /** The skin applied to the item, or null. */
    public ToolSkin skinOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;

        String id = item.getItemMeta().getPersistentDataContainer().get(skinKey, PersistentDataType.STRING);
        return id == null ? null : registry.get(id);
    }

    private boolean isVanilla(ItemStack item) {
        return !weaponItemData.isWeapon(item) && Runeloom.idOf(item) == null;
    }
}
