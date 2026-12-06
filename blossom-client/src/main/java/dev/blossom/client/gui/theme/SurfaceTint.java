package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Color;

/**
 * Paints the surfaces of a Visual Theme with the dark colors of the active Accent Theme (Background and Secondary),
 * so the whole menu carries the theme instead of neutral gray. The amount follows the darkness of the surface
 * ({@link VisualSurface#base()}): Dark and Liquid Glass take the accent fully, Light only gets a faint warm cast
 * so it stays a light theme and the dark text stays readable. Because the factor is continuous, switching the
 * Visual Theme still interpolates smoothly. Pure function; text, toggle knobs, shadows and glass amount are untouched.
 */
public final class SurfaceTint {
    private SurfaceTint() {}

    /** 0 = light surface, 1 = dark surface. */
    static float darkness(int base) {
        double lum = Contrast.luminance(base);
        return (float) Math.max(0.0, Math.min(1.0, (0.20 - lum) / 0.18));   // true dark surfaces (lum < 0.02) saturate at 1
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /** Moves the RGB part toward {@code target} by k, keeps the alpha. */
    private static int mix(int argb, int target, float k) {
        return Color.withAlpha(Color.lerp(argb, target, k), Color.a(argb));
    }

    /** Raises the alpha toward {@code minAlpha} by amount d (never lowers it). */
    private static int lift(int argb, int minAlpha, float d) {
        int a = Color.a(argb);
        return Color.withAlpha(argb, Math.round(lerp(a, Math.max(a, minAlpha), d)));
    }

    public static VisualSurface apply(VisualSurface s, AccentPalette p) {
        float d = darkness(s.base());
        int bg = p.background(), sec = p.secondary(), lt = p.lightAccent();
        float window = lerp(0.03f, 1f, d);
        float panel = lerp(0.06f, 1f, d);
        return new VisualSurface(
            mix(s.base(), bg, lerp(0.03f, 1f, d)),
            mix(s.windowFlat(), bg, window),
            mix(s.glassTint(), bg, window),
            lift(mix(s.sidebar(), sec, lerp(0.35f, 1f, d)), 0x20, d),
            mix(s.divider(), lt, 0.5f * d),
            mix(s.windowBorder(), lt, 0.5f * d),
            s.shadow(),
            lift(mix(s.card(), sec, panel), 0x30, d),
            lift(mix(s.cardHover(), sec, panel), 0x50, d),
            mix(s.cardBorder(), lt, 0.5f * d),
            lift(mix(s.fieldFill(), sec, panel), 0x38, d),
            s.sunken(),
            s.textPrimary(), s.textSecondary(), s.textMuted(),
            mix(s.toggleOffTrack(), lt, 0.35f * d),
            s.toggleKnobOff(), s.danger(), s.selectionAlpha(),
            s.glass(), s.radiusScale());
    }
}
