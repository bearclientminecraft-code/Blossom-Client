package dev.blossom.client.gui.module.setting;

import java.util.Locale;
import java.util.OptionalInt;

/**
 * An RGB color (no alpha), edited in the menu as text. Pure: no Minecraft or GLFW call.
 *
 * <p>Accepted input (typed or pasted, see {@link #parse}): HEX as {@code #RRGGBB}, {@code RRGGBB}, {@code 0xRRGGBB} or the
 * short {@code #RGB}; RGB as three decimal numbers 0..255 separated by comma, semicolon or space ({@code 255, 128, 0}).
 * Stored form: {@code #RRGGBB}.
 */
public final class ColorSetting extends Setting<Integer> {
    private final int def;
    private int rgb;

    /** @param defaultRgb 0xRRGGBB; bits above 24 are dropped */
    public ColorSetting(String id, String nameKey, int defaultRgb) {
        super(id, nameKey);
        this.def = defaultRgb & 0xFFFFFF;
        this.rgb = this.def;
    }

    @Override public Integer get() { return rgb; }
    public int rgb() { return rgb; }
    public void set(int value) { rgb = value & 0xFFFFFF; }

    @Override public String serialize() { return hex(rgb); }

    @Override
    public boolean deserialize(String text) {
        OptionalInt v = parse(text);
        if (v.isEmpty()) return false;
        rgb = v.getAsInt();
        return true;
    }

    @Override public void reset() { rgb = def; }

    /** {@code #RRGGBB}, upper case. */
    public static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }

    /** Characters the color field accepts while typing and pasting. */
    public static boolean allowedChar(int cp) {
        return (cp >= '0' && cp <= '9') || (cp >= 'a' && cp <= 'f') || (cp >= 'A' && cp <= 'F')
            || cp == '#' || cp == 'x' || cp == 'X' || cp == ',' || cp == ';' || cp == ' ';
    }

    /** @return 0xRRGGBB, or empty for anything that is not a complete HEX or RGB color */
    public static OptionalInt parse(String text) {
        if (text == null) return OptionalInt.empty();
        String s = text.strip();
        if (s.isEmpty()) return OptionalInt.empty();
        String[] parts = s.split("[,;\\s]+");
        if (parts.length == 3) {
            int rgb = 0;
            for (String p : parts) {
                if (p.isEmpty() || p.length() > 3) return OptionalInt.empty();
                for (int i = 0; i < p.length(); i++) if (p.charAt(i) < '0' || p.charAt(i) > '9') return OptionalInt.empty();
                int v = Integer.parseInt(p);
                if (v > 255) return OptionalInt.empty();
                rgb = (rgb << 8) | v;
            }
            return OptionalInt.of(rgb);
        }
        if (parts.length != 1) return OptionalInt.empty();
        String h = parts[0];
        if (h.startsWith("#")) h = h.substring(1);
        else if (h.startsWith("0x") || h.startsWith("0X")) h = h.substring(2);
        if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        if (h.length() != 6) return OptionalInt.empty();
        int rgb = 0;
        for (int i = 0; i < 6; i++) {
            int d = Character.digit(h.charAt(i), 16);
            if (d < 0) return OptionalInt.empty();
            rgb = (rgb << 4) | d;
        }
        return OptionalInt.of(rgb);
    }
}
