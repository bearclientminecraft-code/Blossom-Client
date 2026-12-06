package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Color;

/**
 * Everything a Visual Theme decides: surfaces, borders, text, shadows and glass amount. Colors are ARGB.
 * {@code base} is an OPAQUE approximation of the window color, used only for contrast math (glass has no fixed color).
 * {@code glass} is 0..1 (0 flat, 1 Liquid Glass) and is interpolated during theme transitions.
 */
public record VisualSurface(
    int base, int windowFlat, int glassTint, int sidebar, int divider, int windowBorder, int shadow,
    int card, int cardHover, int cardBorder, int fieldFill, int sunken,
    int textPrimary, int textSecondary, int textMuted,
    int toggleOffTrack, int toggleKnobOff, int danger, int selectionAlpha,
    float glass, float radiusScale) {

    public static VisualSurface lerp(VisualSurface a, VisualSurface b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        return new VisualSurface(
            Color.lerp(a.base, b.base, t), Color.lerp(a.windowFlat, b.windowFlat, t), Color.lerp(a.glassTint, b.glassTint, t),
            Color.lerp(a.sidebar, b.sidebar, t), Color.lerp(a.divider, b.divider, t), Color.lerp(a.windowBorder, b.windowBorder, t),
            Color.lerp(a.shadow, b.shadow, t), Color.lerp(a.card, b.card, t), Color.lerp(a.cardHover, b.cardHover, t),
            Color.lerp(a.cardBorder, b.cardBorder, t), Color.lerp(a.fieldFill, b.fieldFill, t), Color.lerp(a.sunken, b.sunken, t),
            Color.lerp(a.textPrimary, b.textPrimary, t), Color.lerp(a.textSecondary, b.textSecondary, t),
            Color.lerp(a.textMuted, b.textMuted, t), Color.lerp(a.toggleOffTrack, b.toggleOffTrack, t),
            Color.lerp(a.toggleKnobOff, b.toggleKnobOff, t), Color.lerp(a.danger, b.danger, t),
            Math.round(a.selectionAlpha + (b.selectionAlpha - a.selectionAlpha) * t),
            a.glass + (b.glass - a.glass) * t, a.radiusScale + (b.radiusScale - a.radiusScale) * t);
    }
}
