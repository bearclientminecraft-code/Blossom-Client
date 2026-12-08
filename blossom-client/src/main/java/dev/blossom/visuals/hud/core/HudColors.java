package dev.blossom.visuals.hud.core;

/** ARGB helpers. */
public final class HudColors {
    private HudColors() {}

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            out |= (Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return out;
    }

    public static int withAlpha(int argb, int alpha) { return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24); }

    /** Multiplies the alpha channel by {@code m} (0..1). */
    public static int mulAlpha(int argb, float m) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, m)));
        return withAlpha(argb, a);
    }
}
