package me.model.arsenalWorkshop.magazine;

import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Shows "Magazine | current / capacity" on the action bar while a player holds a magazine.
 * One timer covers every player; the only state is the set of UUIDs currently shown.
 */
public final class MagazineHudService {
    private final MagazineItemData magazineItemData;
    private final MagazineRegistry registry;
    private final Set<UUID> shown = new HashSet<>();

    public MagazineHudService(MagazineItemData magazineItemData, MagazineRegistry registry, SchedulerManager schedulerManager) {
        this.magazineItemData = Objects.requireNonNull(magazineItemData, "magazineItemData");
        this.registry = Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(schedulerManager, "schedulerManager").runTimer(this::tick, 10L, 4L);
    }

    private void tick() {
        Set<UUID> now = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            ItemStack held = player.getInventory().getItemInMainHand();
            String id = magazineItemData.readMagazineId(held);
            MagazineTemplate template = id == null ? null : registry.get(id);
            if (template == null) continue;

            int ammo = Math.min(magazineItemData.readCurrentAmmo(held), template.getCapacity());
            player.sendActionBar(line(template, ammo));
            now.add(player.getUniqueId());
        }

        for (UUID uuid : shown) {
            if (now.contains(uuid)) continue;
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) player.sendActionBar(Component.empty());
        }
        shown.clear();
        shown.addAll(now);
    }

    private Component line(MagazineTemplate template, int ammo) {
        TextColor color = ammo <= 0 ? NamedTextColor.RED
                : ammo * 5 <= template.getCapacity() ? NamedTextColor.GOLD
                : NamedTextColor.YELLOW;
        String name = template.getDisplayName() != null ? template.getDisplayName() : template.getId();
        return Component.text()
                .append(styled(name, NamedTextColor.WHITE))
                .append(styled(" | ", NamedTextColor.GRAY))
                .append(styled(ammo + " / " + template.getCapacity(), color))
                .build();
    }

    private Component styled(String text, TextColor color) {
        return Component.text(text, color)
                .decoration(TextDecoration.BOLD, true)
                .shadowColor(ShadowColor.shadowColor(0xFF000000));
    }
}
