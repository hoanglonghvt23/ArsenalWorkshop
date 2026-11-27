package me.model.arsenalWorkshop.item;

/** Shared bar rendering for item tooltips (legacy '&' color codes). */
public final class TooltipBars {
    public static final String DIVIDER = "&8&m                              ";
    private static final int SEGMENTS = 10;
    private static final char SEGMENT = '■'; // ■
    private static final String PAD = "            ";

    private TooltipBars() {
    }

    /** Three-step rating color: red (low), yellow (medium), green (high). {@code quality} is 0..1 where higher is better. */
    public static String rating(double quality) {
        if (quality < 1.0 / 3.0) return "&c";
        if (quality < 2.0 / 3.0) return "&e";
        return "&a";
    }

    public static String bar(String label, double ratio, String color) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, ratio)) * SEGMENTS);
        StringBuilder sb = new StringBuilder("&7").append(label).append(PAD, 0, Math.max(1, 12 - label.length()));
        sb.append(color);
        for (int i = 0; i < SEGMENTS; i++) {
            if (i == filled) sb.append("&8");
            sb.append(SEGMENT);
        }
        return sb.toString();
    }
}
