package dev.blossom.render.core;

/** ARGB int helpers. Pure Java, no Minecraft dependency. */
public final class Color {
    private Color() {}

    public static int argb(int a, int r, int g, int b) {
        return (c8(a) << 24) | (c8(r) << 16) | (c8(g) << 8) | c8(b);
    }

    public static int rgba(float r, float g, float b, float a) {
        return argb(Math.round(a * 255f), Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
    }

    public static int a(int c) { return c >>> 24; }
    public static int r(int c) { return (c >> 16) & 0xFF; }
    public static int g(int c) { return (c >> 8) & 0xFF; }
    public static int b(int c) { return c & 0xFF; }

    public static int withAlpha(int c, int alpha) { return (c8(alpha) << 24) | (c & 0x00FFFFFF); }

    public static int mulAlpha(int c, float f) { return withAlpha(c, Math.round(a(c) * clamp01(f))); }

    /** Per-channel linear interpolation, t clamped to [0,1]. */
    public static int lerp(int c0, int c1, float t) {
        return lerpExtrapolated(c0, c1, clamp01(t));
    }

    /** Per-channel interpolation where t may leave [0,1]; channels are clamped to 0..255. */
    public static int lerpExtrapolated(int c0, int c1, float t) {
        return argb(
            Math.round(a(c0) + (a(c1) - a(c0)) * t),
            Math.round(r(c0) + (r(c1) - r(c0)) * t),
            Math.round(g(c0) + (g(c1) - g(c0)) * t),
            Math.round(b(c0) + (b(c1) - b(c0)) * t));
    }

    public static int hsb(float h, float s, float v, float alpha) {
        int rgb = java.awt.Color.HSBtoRGB(h, s, v);
        return withAlpha(rgb, Math.round(clamp01(alpha) * 255f));
    }

    static int c8(int v) { return v < 0 ? 0 : Math.min(v, 255); }
    static float clamp01(float v) { return v < 0f ? 0f : Math.min(v, 1f); }
}
