package me.model.arsenalWorkshop.item;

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


    public List<String> build(WeaponTemplate weapon) {
        List<String> lines = new ArrayList<>();
        lines.add("&6&l" + weapon.getWeaponType().name() + " &8• " + fireMode(weapon));
        lines.add("&8&m                              ");

        DamageTemplate damage = weapon.getDamage();
        if (damage != null) {
            lines.add(bar("Damage", damage.getBody() / MAX_DAMAGE, "&c"));
            lines.add(bar("Headshot", damage.getHead() / MAX_DAMAGE, "&c"));
        }

        lines.add(bar("Fire Rate", weapon.getFireRateRpm() / MAX_RPM, "&e"));
        lines.add(bar("Range", weapon.getRange() / MAX_RANGE, "&b"));
        lines.add(bar("Accuracy", 1.0 - weapon.getSpread() / MAX_SPREAD, "&a"));

        ReloadTemplate reload = weapon.getReload();
        if (reload != null) {
            lines.add(bar("Reload", 1.0 - reload.getDuration() / MAX_RELOAD, "&a"));
        }

        PenetrationTemplate pen = weapon.getPenetration();
        if (pen != null) {
            lines.add(bar("Armor Pen.", pen.getArmor(), "&d"));
            lines.add(bar("Wall Pen.", pen.getWall() / MAX_WALL, "&d"));
        }

        if (weapon.getJamChance() > 0) {
            lines.add(bar("Jam Risk", weapon.getJamChance() / MAX_JAM, "&c"));
        }

        return lines.stream().map(l -> ChatColor.translateAlternateColorCodes('&', l)).toList();
    }

    private static String bar(String label, double ratio, String color) {
        return TooltipBars.bar(label, ratio, color);
    }

    private static String fireMode(WeaponTemplate weapon) {
        FireMode mode = weapon.getFireMode();
        if (mode == null) return "&7-";
        return switch (mode) {
            case SEMI_AUTO -> "&7Semi-auto";
            case BURST -> "&7" + weapon.getBurstShots() + "-round burst";
            case AUTO -> "&7Full-auto";
        };
    }

}
