package dev.blossom.visuals.module;

/**
 * Pure color math of the Atmosphere module (no Minecraft types, so it can be checked without the game). All colors are
 * 0xRRGGBB ints. Saturation and brightness are factors, 1.0 = unchanged.
 */
public final class AtmosphereColors {
    private AtmosphereColors() {}

    /** The four colors Atmosphere paints with: sky and clouds, horizon (fog), screen tone (lighting), screen edge. */
    public record Tones(int sky, int horizon, int tone, int edge) {}

    /** Tones from the five-color accent theme: background and secondary are not used on purpose, they are too dark for a world tint. */
    public static Tones fromTheme(int background, int accent, int lightAccent, int highlight) {
        return new Tones(
            mix(background, accent, 0.55f),
            mix(accent, lightAccent, 0.5f),
            accent & 0xFFFFFF,
            mix(accent, highlight, 0.35f));
    }

    /** Tones from one custom color. */
    public static Tones fromColor(int rgb) {
        int c = rgb & 0xFFFFFF;
        return new Tones(mix(c, 0x000000, 0.15f), mix(c, 0xFFFFFF, 0.25f), c, mix(c, 0xFFFFFF, 0.1f));
    }

    public static Tones adjust(Tones t, float saturation, float brightness) {
        return new Tones(adjust(t.sky(), saturation, brightness), adjust(t.horizon(), saturation, brightness),
            adjust(t.tone(), saturation, brightness), adjust(t.edge(), saturation, brightness));
    }

    /** HSV round trip: saturation and value are multiplied and clamped to 0..1, the hue is kept. */
    public static int adjust(int rgb, float saturation, float brightness) {
        float r = ((rgb >> 16) & 0xFF) / 255f, g = ((rgb >> 8) & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h;
        if (d <= 0f) h = 0f;
        else if (max == r) h = ((g - b) / d + 6f) % 6f;
        else if (max == g) h = (b - r) / d + 2f;
        else h = (r - g) / d + 4f;
        float s = max <= 0f ? 0f : d / max;
        s = clamp01(s * saturation);
        float v = clamp01(max * brightness);
        float c = v * s, x = c * (1f - Math.abs(h % 2f - 1f)), m = v - c;
        float rr, gg, bb;
        int sector = (int) Math.floor(h) % 6;
        switch (sector) {
            case 0 -> { rr = c; gg = x; bb = 0; }
            case 1 -> { rr = x; gg = c; bb = 0; }
            case 2 -> { rr = 0; gg = c; bb = x; }
            case 3 -> { rr = 0; gg = x; bb = c; }
            case 4 -> { rr = x; gg = 0; bb = c; }
            default -> { rr = c; gg = 0; bb = x; }
        }
        return pack(rr + m, gg + m, bb + m);
    }

    public static int mix(int a, int b, float t) {
        t = clamp01(t);
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Moves {@code base} toward {@code tint} by {@code k} (0 = base, 1 = tint). */
    public static int blend(int base, int tint, float k) { return mix(base, tint, k); }

    /** Perceived brightness 0..1 (Rec. 709 weights on the stored values). */
    public static float luminance(int rgb) {
        return 0.2126f * ((rgb >> 16) & 0xFF) / 255f + 0.7152f * ((rgb >> 8) & 0xFF) / 255f + 0.0722f * (rgb & 0xFF) / 255f;
    }

    /**
     * How much of the tint color a vanilla color may take: 1 for a bright (day) color, falling to 0 for a dark (night)
     * one, so a tint never turns the night sky or the night fog into a lit one.
     */
    public static float dayFactor(int vanillaRgb) { return clamp01(luminance(vanillaRgb) / 0.6f); }

    public static int scale(int rgb, float f) {
        f = clamp01(f);
        return pack(((rgb >> 16) & 0xFF) / 255f * f, ((rgb >> 8) & 0xFF) / 255f * f, (rgb & 0xFF) / 255f * f);
    }

    public static int pack(float r, float g, float b) {
        return (Math.round(clamp01(r) * 255f) << 16) | (Math.round(clamp01(g) * 255f) << 8) | Math.round(clamp01(b) * 255f);
    }

    public static float clamp01(float v) { return v != v ? 0f : v < 0f ? 0f : Math.min(v, 1f); }
}
