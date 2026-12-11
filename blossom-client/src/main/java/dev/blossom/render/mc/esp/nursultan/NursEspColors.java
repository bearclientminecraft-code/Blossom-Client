package dev.blossom.render.mc.esp.nursultan;

/** Color helpers. Port of the used subset of Nursultan {@code game.runtime.sY} (HSB/HSV color utilities). */
public final class NursEspColors {
    private NursEspColors() {}

    /** was: sY.m_super(int baseArgb, int hueShift, float alpha) — hue-cycled rainbow color with alpha 0..1. */
    public static int rainbow(int baseHueArgb, int hueShift, float alpha) {
        float baseHue = rgbToHue(baseHueArgb);
        float hue = (baseHue + hueShift / 360.0f) % 1.0f;
        int rgb = hsvToRgb(hue, 1.0f, 1.0f);
        return withAlpha(rgb, alpha);
    }

    /** was: sY.m_while() — advancing hue step (per-frame hue drift). */
    public static int hueStep(long tick) {
        return (int) ((tick % 360));
    }

    /** was: sY.m_static(int argb, float alpha) — set/lerp the alpha of a color, 0..255. */
    public static int withAlpha(int argb, float alpha) {
        int a = (int) (Math.max(0f, Math.min(1f, alpha)) * 255.0f);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** was: sY.m_static(int argb, float whiteAmount) — mix towards white (the flash on the animation). */
    public static int mixWhite(int argb, float amount) {
        float a = Math.max(0f, Math.min(1f, amount));
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        r += (int) ((255 - r) * a);
        g += (int) ((255 - g) * a);
        b += (int) ((255 - b) * a);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static float rgbToHue(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        float max = Math.max(r, Math.max(g, b)) / 255f;
        float min = Math.min(r, Math.min(g, b)) / 255f;
        if (max <= 0f) return 0f;
        float d = max - min;
        float hue;
        if (max == r / 255f) hue = ((g - b) / 255f / d) % 6f;
        else if (max == g / 255f) hue = (b - r) / 255f / d + 2f;
        else hue = (r - g) / 255f / d + 4f;
        hue /= 6f;
        return hue < 0 ? hue + 1f : hue;
    }

    public static int hsvToRgb(float h, float s, float v) {
        int r, g, b;
        int i = (int) (h * 6);
        float f = h * 6 - i;
        float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        switch (i % 6) {
            case 0 -> { r = (int) (v * 255); g = (int) (t * 255); b = (int) (p * 255); }
            case 1 -> { r = (int) (q * 255); g = (int) (v * 255); b = (int) (p * 255); }
            case 2 -> { r = (int) (p * 255); g = (int) (v * 255); b = (int) (t * 255); }
            case 3 -> { r = (int) (p * 255); g = (int) (q * 255); b = (int) (v * 255); }
            case 4 -> { r = (int) (t * 255); g = (int) (p * 255); b = (int) (v * 255); }
            default -> { r = (int) (v * 255); g = (int) (p * 255); b = (int) (q * 255); }
        }
        return (r << 16) | (g << 8) | b;
    }
}
