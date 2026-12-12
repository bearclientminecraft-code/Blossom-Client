package dev.blossom.render.mc.esp;

import java.awt.Color;

/** Port of the sY color helpers the Nursultan Target ESP renderers use. Pure (no Minecraft types). ARGB ints. */
public final class NColor {
    private NColor() {}

    public static final int RED = 0xFFFF0000;   // the -65536 base color of all three renderers

    public static int alpha(int c) { return c >>> 24; }
    public static int red(int c) { return (c >> 16) & 255; }
    public static int green(int c) { return (c >> 8) & 255; }
    public static int blue(int c) { return c & 255; }
    public static int argb(int a, int r, int g, int b) { return (a << 24) | (r << 16) | (g << 8) | b; }

    /** sY.m_static(color, alpha): replaces the alpha channel (clamped 0..255). */
    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
    }

    private static float lerp(float t, float a, float b) { return a + t * (b - a); }

    /** sY.m_super(int, int, float): per-channel RGB lerp, t clamped to [0, 1]; alpha lerped too. */
    public static int lerpRgb(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return argb((int) lerp(t, alpha(a), alpha(b)), (int) lerp(t, red(a), red(b)),
            (int) lerp(t, green(a), green(b)), (int) lerp(t, blue(a), blue(b)));
    }

    /** sY.m_while(int, int, float): lerp in HSB space, alpha lerped linearly. */
    public static int lerpHsb(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        float[] ha = Color.RGBtoHSB(red(a), green(a), blue(a), null);
        float[] hb = Color.RGBtoHSB(red(b), green(b), blue(b), null);
        int rgb = Color.HSBtoRGB(lerp(t, ha[0], hb[0]), lerp(t, ha[1], hb[1]), lerp(t, ha[2], hb[2]));
        return withAlpha(rgb, (int) lerp(t, alpha(a), alpha(b)));
    }

    /** sY.m_super(int, float): channels divided by {@code f} and capped at 255 (brighter for f below 1). */
    public static int brighter(int c, float f) {
        int r = red(c), g = green(c), b = blue(c), a = alpha(c);
        int k = (int) (1.0f / (1.0f - f));
        if (r == 0 && g == 0 && b == 0) return argb(a, k, k, k);
        if (r > 0 && r < k) r = k;
        if (g > 0 && g < k) g = k;
        if (b > 0 && b < k) b = k;
        return argb(a, Math.min((int) (r / f), 255), Math.min((int) (g / f), 255), Math.min((int) (b / f), 255));
    }

    /** ASSUMED sY.m_while(int, float) (not among the analysed methods): scales the RGB channels by {@code f}, alpha kept. */
    public static int scale(int c, float f) {
        return argb(alpha(c), (int) (red(c) * f), (int) (green(c) * f), (int) (blue(c) * f));
    }

    /** sY.m_super(int,int,int,int): triangle wave in time between two colors. {@code periodMs} divides the clock. */
    public static int wave(long millis, int periodMs, int offset, int c1, int c2) {
        int v = (int) (((millis / (long) periodMs) + (long) offset) % 360L);
        v = (v < 180 ? v : 360 - v) * 2;
        return lerpHsb(c1, c2, v / 360.0f);
    }

    /** sY.m_super(float hue): the theme wave used for every ESP vertex (period 4, offset = hue, brighter(0.8) to scale(0.5)). */
    public static int themeWave(long millis, float hue, int theme) {
        return wave(millis, 4, (int) hue, brighter(theme, 0.8f), scale(theme, 0.5f));
    }
}
