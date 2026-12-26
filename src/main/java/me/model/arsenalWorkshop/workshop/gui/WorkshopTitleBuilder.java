package me.model.arsenalWorkshop.workshop.gui;

import com.model.runeloom.Runeloom;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Builds an inventory title that draws the workshop background and all dynamic text.
 * <p>
 * The cursor starts at x=8 (where the vanilla title is drawn). Every piece is placed by moving the cursor with the
 * {@code arsenal:ws_space} font (pure advance glyphs), so nothing but the title is needed. Text uses the
 * {@code arsenal:ws_y<top>} fonts, which are the vanilla ASCII font shifted down so its top edge lands on y=&lt;top&gt;.
 */
public final class WorkshopTitleBuilder {
    public enum Align { LEFT, CENTER, RIGHT }

    private static final Key SPACE_FONT = Key.key("arsenal", "ws_space");
    private static final int TITLE_X = 8;

    private final double glyphExtra;
    private Component title = Component.empty();
    private double cursor = TITLE_X;

    public WorkshopTitleBuilder(double glyphExtra) {
        this.glyphExtra = glyphExtra;
    }

    /** Draws a Runeloom glyph, which must exist, with its left edge at container x. */
    public WorkshopTitleBuilder glyph(String id, int x) {
        moveTo(x);
        title = title.append(Component.text(Runeloom.glyphText(id))
                .color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none()));
        // Runeloom counts the one pixel gap after the picture, glyphExtra is that gap.
        cursor += Runeloom.glyphWidth(id) - 1 + glyphExtra;
        return this;
    }

    /** Normal 8 px text (ws_y fonts) whose top edge is at {@code top}. */
    public WorkshopTitleBuilder text(String text, int top, int zoneX, int zoneWidth, Align align, TextColor color) {
        return text(text, top, zoneX, zoneWidth, align, color, false);
    }

    /**
     * Draws text whose top edge is at {@code top} (one of the generated fonts) inside the zone [zoneX, zoneX+zoneWidth].
     * Small text uses the 6 px ws_s fonts. Text that is too wide is shortened with "..".
     */
    public WorkshopTitleBuilder text(String text, int top, int zoneX, int zoneWidth, Align align, TextColor color, boolean small) {
        String fitted = GlyphWidths.fit(text, zoneWidth, small);
        int width = GlyphWidths.width(fitted, small);
        int x = switch (align) {
            case LEFT -> zoneX;
            case CENTER -> zoneX + (zoneWidth - width) / 2;
            case RIGHT -> zoneX + zoneWidth - width;
        };

        moveTo(x);
        title = title.append(Component.text(fitted)
                .font(Key.key("arsenal", (small ? "ws_s" : "ws_y") + top))
                .color(color));
        cursor += width;
        return this;
    }

    public Component build() {
        return title;
    }

    private void moveTo(int x) {
        int delta = (int) Math.round(x - cursor);
        if (delta == 0) return;

        StringBuilder chars = new StringBuilder();
        int remaining = Math.abs(delta);
        int base = delta > 0 ? 0xE200 : 0xE210;

        while (remaining > 0) {
            int bit = Integer.highestOneBit(Math.min(remaining, 128));
            chars.append((char) (base + Integer.numberOfTrailingZeros(bit)));
            remaining -= bit;
        }

        title = title.append(Component.text(chars.toString()).font(SPACE_FONT));
        cursor = x;
    }
}
