package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Color;

/** The five colors of an accent theme (ARGB, opaque). Order matches the specification table. */
public record AccentPalette(int background, int secondary, int accent, int lightAccent, int highlight) {
    public static AccentPalette lerp(AccentPalette a, AccentPalette b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        return new AccentPalette(Color.lerp(a.background, b.background, t), Color.lerp(a.secondary, b.secondary, t),
            Color.lerp(a.accent, b.accent, t), Color.lerp(a.lightAccent, b.lightAccent, t), Color.lerp(a.highlight, b.highlight, t));
    }

    public int[] asArray() { return new int[] {background, secondary, accent, lightAccent, highlight}; }
}
