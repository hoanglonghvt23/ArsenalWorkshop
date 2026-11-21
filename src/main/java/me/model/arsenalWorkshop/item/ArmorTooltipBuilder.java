package me.model.arsenalWorkshop.item;

import dev.lone.itemsadder.api.CustomStack;
import me.model.arsenalWorkshop.armor.template.ArmorTemplate;
import me.model.arsenalWorkshop.registry.ArmorRegistry;
import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Adds the bulletproof-armor stat tooltip to ItemsAdder armor items that have an armor template. */
public final class ArmorTooltipBuilder {
    private static final String HEADER_MARKER = "BULLETPROOF";

    private final ArmorRegistry registry;

    public ArmorTooltipBuilder(ArmorRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /** Appends the tooltip to the item's lore; items without an armor template are left untouched. */
    public ItemStack decorate(ItemStack item) {
        if (item == null || item.getType().isAir()) return item;

        CustomStack custom = CustomStack.byItemStack(item);
        if (custom == null) return item;

        ArmorTemplate template = registry.get(custom.getId());
        if (template == null || !template.isEnabled()) return item;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        List<String> lore = new ArrayList<>();
        if (meta.hasLore() && meta.getLore() != null) {
            lore.addAll(meta.getLore());
            for (String line : lore) {
                String stripped = ChatColor.stripColor(line);
                if (stripped != null && stripped.contains(HEADER_MARKER)) return item; // already decorated
            }
        }
        lore.addAll(build(template));
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public List<String> build(ArmorTemplate armor) {
        List<String> lines = new ArrayList<>();
        lines.add("&6&l" + HEADER_MARKER + " " + armor.getSlot().name() + " &8• &7Protects " + covers(armor));
        lines.add(TooltipBars.DIVIDER);
        lines.add(TooltipBars.bar("Protection", armor.getBlockRatio(), "&b"));
        // Higher threshold = it keeps working against stronger armor-piercing weapons.
        lines.add(TooltipBars.bar("Pierce Resist", armor.getPenetrationThreshold(), "&d"));
        return lines.stream().map(l -> ChatColor.translateAlternateColorCodes('&', l)).toList();
    }

    private static String covers(ArmorTemplate armor) {
        return switch (armor.getSlot()) {
            case HELMET -> "head";
            case CHESTPLATE -> "body";
            case LEGGINGS, FEET -> "legs";
        };
    }
}
