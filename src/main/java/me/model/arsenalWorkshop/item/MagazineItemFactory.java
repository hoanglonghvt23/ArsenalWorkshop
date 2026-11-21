package me.model.arsenalWorkshop.item;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import me.model.arsenalWorkshop.magazine.MagazineItemData;
import me.model.arsenalWorkshop.magazine.MagazineRuntime;
import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public final class MagazineItemFactory {
    private final MagazineRegistry registry;
    private final MagazineItemData magazineItemData;

    public MagazineItemFactory(MagazineRegistry registry, MagazineItemData magazineItemData) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.magazineItemData = Objects.requireNonNull(magazineItemData, "magazineItemData");
    }

    public ItemStack create(String magazineId) {
        MagazineTemplate template = registry.get(magazineId);
        if (template == null) throw new IllegalArgumentException("Unknown magazine: " + magazineId);

        return create(magazineId, template.getCapacity());
    }

    public ItemStack create(String magazineId, int currentAmmo) {
        MagazineTemplate template = registry.get(magazineId);
        if (template == null) throw new IllegalArgumentException("Unknown magazine: " + magazineId);

        ItemStack item = ItemsAdder.getCustomItem(magazineId);
        if (item == null) throw new IllegalArgumentException("ItemsAdder item could not be created: " + magazineId);
        MagazineRuntime runtime = new MagazineRuntime(template.getId(), Math.max(0, Math.min(currentAmmo, template.getCapacity())));

        magazineItemData.writeRuntime(item, runtime);

        return item;
    }
}