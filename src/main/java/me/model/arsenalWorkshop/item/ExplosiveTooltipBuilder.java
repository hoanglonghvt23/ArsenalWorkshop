package me.model.arsenalWorkshop.item;

import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.effect.DamageEffectTemplate;
import me.model.arsenalWorkshop.explosive.effect.FireEffectTemplate;
import me.model.arsenalWorkshop.explosive.effect.SmokeEffectTemplate;
import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

/** Builds the stat tooltip shown on throwable explosives. */
public final class ExplosiveTooltipBuilder {
    private static final double MAX_DAMAGE = 30.0;
    private static final double MAX_RADIUS = 12.0;
    private static final double MAX_FUSE_TICKS = 100.0;

    public List<String> build(ExplosiveTemplate explosive) {
        List<String> lines = new ArrayList<>();
        lines.add("&6&lEXPLOSIVE &8• &7Throwable");
        lines.add(TooltipBars.DIVIDER);

        double damage = 0;
        double radius = 0;
        List<String> tags = new ArrayList<>();
        for (ExplosiveEffectTemplate effect : explosive.getEffects()) {
            if (effect instanceof DamageEffectTemplate d) {
                damage = Math.max(damage, d.damage());
                radius = Math.max(radius, d.radius());
            } else if (effect instanceof FireEffectTemplate f) {
                radius = Math.max(radius, f.radius());
            } else if (effect instanceof SmokeEffectTemplate s) {
                radius = Math.max(radius, s.radius());
            }
            String tag = switch (effect.getType()) {
                case KNOCKBACK -> "Knockback";
                case POTION -> "Status";
                case FLASH -> "Flash";
                case FIRE -> "Fire";
                case SMOKE -> "Smoke";
                case TERRAIN -> "Terrain";
                case ZONE -> "Zone";
                default -> null;
            };
            if (tag != null && !tags.contains(tag)) tags.add(tag);
        }

        if (damage > 0) lines.add(TooltipBars.bar("Damage", damage / MAX_DAMAGE, "&c"));
        if (radius > 0) lines.add(TooltipBars.bar("Radius", radius / MAX_RADIUS, "&b"));
        // A short fuse leaves the target less time to react, so it fills the bar.
        lines.add(TooltipBars.bar("Fuse Speed", 1.0 - explosive.getFuseTicks() / MAX_FUSE_TICKS, "&e"));

        if (!tags.isEmpty()) {
            lines.add("&7Effects: &f" + String.join("&7, &f", tags));
        }

        return lines.stream().map(l -> ChatColor.translateAlternateColorCodes('&', l)).toList();
    }
}
