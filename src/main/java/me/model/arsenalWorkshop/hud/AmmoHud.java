package me.model.arsenalWorkshop.hud;

import me.model.arsenalWorkshop.workshop.gui.GlyphWidths;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Action bar lines drawn to the right of the hotbar with the {@code arsenal:ammo_hud} font (shared by the weapon and
 * magazine HUDs). The action bar is centered, so a leading advance S moves a block of width w to start at (S - w) / 2
 * from the screen center; with the block starting at START_X, S = 2 * START_X + w.
 */
public final class AmmoHud {
    private static final Key HUD_FONT = Key.key("arsenal", "ammo_hud");
    private static final Key SPACE_FONT = Key.key("arsenal", "ws_space");
    private static final String ICON_CHAR = "";
    /** Pixels from the screen center to the left edge of the block (the hotbar edge is at 91). */
    private static final int START_X = 98;
    private static final int ICON_GAP = 4;
    private static final int ICON_ADVANCE = 9;

    private AmmoHud() {
    }

    /** Bullet icon followed by the value. */
    public static Component ammoLine(String value, TextColor color) {
        int width = GlyphWidths.width(value, false) + ICON_GAP + ICON_ADVANCE;
        return Component.text()
                .append(rightOfHotbar(width))
                .append(Component.text(ICON_CHAR, NamedTextColor.WHITE).font(HUD_FONT).shadowColor(ShadowColor.shadowColor(0x00000000)))
                .append(spacer(ICON_GAP))
                .append(text(value, color))
                .build();
    }

    /** Plain text (status messages) at the same place. */
    public static Component textLine(String text, TextColor color) {
        return Component.text()
                .append(rightOfHotbar(GlyphWidths.width(text, false)))
                .append(text(text, color))
                .build();
    }

    private static Component text(String text, TextColor color) {
        return Component.text(text, color).font(HUD_FONT).shadowColor(ShadowColor.shadowColor(0xFF000000));
    }

    private static Component rightOfHotbar(int contentWidth) {
        return spacer(2 * START_X + contentWidth);
    }

    private static Component spacer(int pixels) {
        StringBuilder glyphs = new StringBuilder();
        int rest = pixels;
        while (rest >= 128) {
            glyphs.append((char) 0xE207);
            rest -= 128;
        }
        for (int bit = 0; bit < 7; bit++) {
            if ((rest & (1 << bit)) != 0) glyphs.append((char) (0xE200 + bit));
        }
        return Component.text(glyphs.toString()).font(SPACE_FONT);
    }
}
