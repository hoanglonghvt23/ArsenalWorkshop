package me.model.arsenalWorkshop.workshop.gui;

/**
 * Advance widths (glyph width + 1 px spacing) of the vanilla ASCII font, which the workshop row fonts reuse.
 * The small font draws the same glyphs at 0.75 scale: advance = floor(0.5 + glyphWidth * 0.75) + 1, space = 3.
 */
public final class GlyphWidths {
    private static final double SMALL_SCALE = 0.75;

    private GlyphWidths() {
    }

    static int advance(char c, boolean small) {
        if (c == ' ') return small ? 3 : 4;

        int normal = normalAdvance(c);
        if (!small) return normal;

        return (int) Math.floor(0.5 + (normal - 1) * SMALL_SCALE) + 1;
    }

    private static int normalAdvance(char c) {
        return switch (c) {
            case '!', ',', '.', ':', ';', 'i', '|' -> 2;
            case '\'', 'l', '`' -> 3;
            case 'I', '[', ']', 't' -> 4;
            case '"', '(', ')', '*', '<', '>', 'f', 'k', '{', '}' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }

    public static int width(String text, boolean small) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) width += advance(text.charAt(i), small);
        return width;
    }

    /** Shortens the text with ".." until it fits into maxWidth pixels. */
    static String fit(String text, int maxWidth, boolean small) {
        if (width(text, small) <= maxWidth) return text;
        String cut = text;
        while (!cut.isEmpty() && width(cut + "..", small) > maxWidth) cut = cut.substring(0, cut.length() - 1);
        return cut.stripTrailing() + "..";
    }
}
