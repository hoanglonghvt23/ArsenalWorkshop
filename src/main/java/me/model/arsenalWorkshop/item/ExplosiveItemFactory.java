package me.model.arsenalWorkshop.item;

import dev.lone.itemsadder.api.ItemsAdder;
import me.model.arsenalWorkshop.explosive.data.ExplosiveItemData;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.registry.ExplosiveRegistry;
import org.bukkit.inventory.ItemStack;

import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ExplosiveItemFactory {

    private final ExplosiveRegistry registry;
    private final ExplosiveItemData explosiveItemData;
    private final ExplosiveTooltipBuilder tooltipBuilder = new ExplosiveTooltipBuilder();

    public ExplosiveItemFactory(ExplosiveRegistry registry, ExplosiveItemData explosiveItemData) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.explosiveItemData = Objects.requireNonNull(explosiveItemData, "explosiveItemData");
    }

    public ItemStack create(String explosiveId) {
        ExplosiveTemplate template = registry.get(explosiveId);
        if (template == null) throw new IllegalArgumentException("Unknown explosive: " + explosiveId);
        if (!template.isEnabled()) throw new IllegalArgumentException("Explosive is disabled: " + explosiveId);

        ItemStack item = ItemsAdder.getCustomItem(explosiveId);
        if (item == null) throw new IllegalArgumentException("ItemsAdder item could not be created: " + explosiveId);

        explosiveItemData.write(item, explosiveId);

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) lore.addAll(meta.getLore());
            lore.addAll(tooltipBuilder.build(template));
            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }
}