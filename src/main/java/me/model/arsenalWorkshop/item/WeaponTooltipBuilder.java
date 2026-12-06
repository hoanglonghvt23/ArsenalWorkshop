package me.model.arsenalWorkshop.item;

import me.model.arsenalWorkshop.magazine.MagazineTemplate;
import me.model.arsenalWorkshop.registry.MagazineRegistry;
import me.model.arsenalWorkshop.weapon.template.DamageTemplate;
import me.model.arsenalWorkshop.weapon.template.PenetrationTemplate;
import me.model.arsenalWorkshop.weapon.template.ReloadTemplate;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import me.model.arsenalWorkshop.weapon.type.FireMode;
import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

/** Builds the stat tooltip (item lore) shown on weapon items: a bar plus the exact number per stat. */
public final class WeaponTooltipBuilder {

    // Value that fills the whole bar. Tune these to rebalance how full the bars look.
    private static final double MAX_DAMAGE = 20.0;
    private static final double MAX_RPM = 1000.0;
    private static final double MAX_RANGE = 250.0;
    private static final double MAX_SPREAD = 6.0;   // lower is better
    private static final double MAX_RELOAD = 6.0;   // lower is better
    private static final double MAX_WALL = 6.0;
    private static final double MAX_JAM = 0.1;

    private final MagazineRegistry magazineRegistry;

    public WeaponTooltipBuilder(MagazineRegistry magazineRegistry) {
        this.magazineRegistry = magazineRegistry;
    }

    public List<String> build(WeaponTemplate weapon) {
        List<String> lines = new ArrayList<>();
        lines.add("&6&l" + weapon.getWeaponType().name() + " &8• " + fireMode(weapon));
        lines.add("&8&m                              ");

        DamageTemplate damage = weapon.getDamage();
        if (damage != null) {
            lines.add(rated("Damage", damage.getBody() / MAX_DAMAGE));
            lines.add(rated("Headshot", damage.getHead() / MAX_DAMAGE));
        }

        lines.add(rated("Fire Rate", weapon.getFireRateRpm() / MAX_RPM));
        lines.add(rated("Range", weapon.getRange() / MAX_RANGE));
        lines.add(rated("Accuracy", 1.0 - weapon.getSpread() / MAX_SPREAD));

        ReloadTemplate reload = weapon.getReload();
        if (reload != null) {
            lines.add(rated("Reload", 1.0 - reload.getDuration() / MAX_RELOAD));
        }

        PenetrationTemplate pen = weapon.getPenetration();
        if (pen != null) {
            lines.add(rated("Armor Pen.", pen.getArmor()));
            lines.add(rated("Wall Pen.", pen.getWall() / MAX_WALL));
        }

        if (weapon.getJamChance() > 0) {
            lines.add(TooltipBars.bar("Jam Risk", weapon.getJamChance() / MAX_JAM, TooltipBars.rating(weapon.getJamChance() / MAX_JAM)));
        }

        if (!weapon.getMagazineIds().isEmpty()) {
            lines.add("&8&m                              ");
            lines.add("&7Magazines:");
            for (String id : weapon.getMagazineIds()) {
                MagazineTemplate magazine = magazineRegistry.get(id);
                if (magazine == null) {
                    lines.add("&8 - &f" + id);
                } else {
                    lines.add("&8 - &f" + magazine.getDisplayName() + " &7(" + magazine.getCapacity() + " rounds)");
                }
            }
        }

        return lines.stream().map(l -> ChatColor.translateAlternateColorCodes('&', l)).toList();
    }

    /** Bar whose color shows how good the stat is: red = low, yellow = medium, green = high. */
    private static String rated(String label, double quality) {
        return TooltipBars.bar(label, quality, TooltipBars.rating(quality));
    }

    private static String fireMode(WeaponTemplate weapon) {
        return weapon.getFireModes().stream()
                .map(mode -> switch (mode) {
                    case SEMI_AUTO -> "Semi-auto";
                    case BURST -> weapon.getBurstShots() + "-round burst";
                    case AUTO -> "Full-auto";
                })
                .collect(java.util.stream.Collectors.joining(" / ", "&7", ""));
    }

}
