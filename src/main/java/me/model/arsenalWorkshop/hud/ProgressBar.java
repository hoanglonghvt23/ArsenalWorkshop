package me.model.arsenalWorkshop.hud;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** The action-bar progress bar of timed actions (repair, treatment, assembly). */
public final class ProgressBar {
    private static final int WIDTH = 20;

    private ProgressBar() {
    }

    /** @param progress 0 to 1 */
    public static Component line(String label, double progress) {
        int filled = (int) Math.round(progress * WIDTH);
        return Component.text(label + "  ", NamedTextColor.GRAY)
                .append(Component.text("|".repeat(filled), NamedTextColor.GREEN))
                .append(Component.text("|".repeat(WIDTH - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text("  " + (int) (progress * 100) + "%", NamedTextColor.GRAY));
    }
}
