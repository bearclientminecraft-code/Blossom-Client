package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;

/**
 * The one place that knows how each Visual Theme paints a surface. Pages and components call these methods and
 * never choose fills, borders or glass themselves, so switching the Visual Theme restyles every tab at once.
 * Liquid Glass layers (all scaled by {@link Theme#glassAmount()} so they fade in during a theme transition):
 * blurred scene + smoked tint, vertical light falloff, diagonal specular streaks, a base border plus a
 * light-to-dark gradient border, and an inner top rim.
 */
public final class Panels {
    private static final int WHITE = 0x00FFFFFF;

    public enum ButtonStyle { PRIMARY, SECONDARY, DANGER }

    private Panels() {}

    /** Corner radius in pixels for a design radius, including the theme's roundness (Liquid Glass is rounder). */
    public static float radius(Theme t, float base, float u) { return base * u * t.radiusScale(); }

    /**
     * Radius of a button, text field or segment of height {@code h}: follows the Corner Radius setting but never exceeds
     * a full capsule (h / 2). At the default setting small controls are still capsules; lowering the slider squares
     * them, so the radius hierarchy (window > card > control) is kept.
     */
    public static float controlRadius(Theme t, float h, float u) { return Math.min(h / 2f, 5f * u * t.radiusScale()); }

    private static int white(int alpha, float k) { return Color.mulAlpha(WHITE | (alpha << 24), k); }

    // ---- window ----
    public static void window(UiCanvas c, Theme t, Rect w, float radius, float u) {
        CornerRadii rad = CornerRadii.of(radius);
        float g = t.glassAmount();
        float hair = c.hairline();

        c.shadow(w, rad, 22f * u, 0f, 6f * u, t.shadow());
        if (g > 0.001f) c.glass(w, rad, t.glassTint());
        if (Color.a(t.windowFlat()) > 0) c.fill(w, rad, t.windowFlat());

        if (g > 0.001f) {
            c.cornerGradient(w, rad, white(0x2C, g), white(0x14, g), white(0x00, g), white(0x0A, g));
            c.pushClip(w);
            float len = w.w() * 1.5f, cx = w.centerX(), cy = w.centerY() + 4f * u;
            c.rotatedRoundRect(cx - len / 2f, cy - 17f * u, len, 34f * u, 17f * u, -0.42f, white(0x08, g));
            c.rotatedRoundRect(cx - len / 2f, cy - 2.5f * u + 14f * u, len, 5f * u, 2.5f * u, -0.42f, white(0x0E, g));
            c.popClip();
        }

        c.border(w, rad, hair, t.windowBorder());
        if (g > 0.001f) {
            c.gradientBorder(w, rad, hair, white(0x8C, g), white(0x30, g), white(0x12, g), white(0x30, g));
            c.hLine(w.x() + radius, w.y() + hair, w.w() - 2f * radius, hair, white(0x58, g));
        }
    }

    public static void sidebar(UiCanvas c, Theme t, Rect sb, float radius) {
        c.fill(sb, CornerRadii.left(radius), t.sidebarSurface());
    }

    // ---- cards ----
    /**
     * @param hover 0..1 hover amount; @param active 0..1 "selected/enabled" amount (accent border and wash)
     */
    public static void card(UiCanvas c, Theme t, Rect r, float radius, float hover, float active) {
        CornerRadii rad = CornerRadii.of(radius);
        float g = t.glassAmount();
        c.fill(r, rad, Color.lerp(t.card(), t.cardHover(), hover));
        if (active > 0.01f) c.fill(r, rad, Color.mulAlpha(t.accentSoft(), active * 0.7f));
        if (g > 0.001f) c.gradient(r, rad, white(0x22, g), white(0x00, g), 90f);

        int base = Color.lerp(t.cardBorder(), Color.withAlpha(t.accent(), 0x90), Math.max(active, hover * 0.45f));
        c.gradientBorder(r, rad, c.hairline(), Color.mulAlpha(base, 1f + 0.9f * g), base, Color.mulAlpha(base, 1f - 0.45f * g), base);
    }

    /** Recessed area inside a card (module settings). */
    public static void sunken(UiCanvas c, Theme t, Rect r, float radius) {
        CornerRadii rad = CornerRadii.of(radius);
        c.fill(r, rad, t.sunken());
        c.border(r, rad, c.hairline(), t.divider());
    }

    // ---- controls ----
    /** Text field background; focus 0..1 draws the accent ring. */
    public static void field(UiCanvas c, Theme t, Rect r, float radius, float focus, float hover) {
        CornerRadii rad = CornerRadii.of(radius);
        c.fill(r, rad, Color.lerp(t.fieldFill(), t.cardHover(), hover * 0.5f));
        c.border(r, rad, c.hairline() * (1f + focus), Color.lerp(t.cardBorder(), Color.withAlpha(t.accent(), 0xD0), focus));
    }

    /**
     * Surface of the search bar (closed circle or expanded pill). Only Theme tokens are used, so every Visual Theme
     * styles it: Dark/Light use the card surface and card border of the theme, Liquid Glass adds real blurred glass,
     * a light falloff and the light-to-dark gradient border. Hover and focus move the border and a wash to the accent.
     *
     * @param hover 0..1; @param focus 0..1; @param press 0..1 (finger/mouse is down)
     */
    public static void searchBar(UiCanvas c, Theme t, Rect r, float hover, float focus, float press) {
        CornerRadii rad = CornerRadii.of(r.h() / 2f);
        float g = t.glassAmount();
        float hair = c.hairline();
        float accentK = Math.max(focus, Math.max(hover * 0.65f, press));

        if (g > 0.001f) c.glass(r, rad, t.glassTint());
        c.fill(r, rad, Color.lerp(t.card(), t.cardHover(), Math.max(hover, press)));
        float wash = Math.min(1f, focus * 0.6f + hover * 0.35f + press * 0.45f);
        if (wash > 0.01f) c.fill(r, rad, Color.mulAlpha(t.accentSoft(), wash));
        if (g > 0.001f) c.cornerGradient(r, rad, white(0x30, g), white(0x10, g), white(0x00, g), white(0x0C, g));

        int border = Color.lerp(t.cardBorder(), Color.withAlpha(t.accent(), 0xE0), accentK);
        float bw = hair * (1f + focus);
        if (g > 0.001f) {
            c.gradientBorder(r, rad, bw, Color.lerp(white(0x8C, g), border, accentK), Color.lerp(white(0x30, g), border, accentK),
                Color.lerp(white(0x12, g), border, accentK), Color.lerp(white(0x30, g), border, accentK));
        } else {
            c.border(r, rad, bw, border);
        }
    }

    /** Draws a button and returns the text color to use on it. */
    public static int button(UiCanvas c, Theme t, Rect r, float radius, float hover, ButtonStyle style) {
        CornerRadii rad = CornerRadii.of(radius);
        switch (style) {
            case PRIMARY -> {
                int hi = Color.lerp(t.accent(), 0xFFFFFFFF, 0.2f);
                c.fill(r, rad, Color.lerp(t.accent(), hi, hover));
                return t.onAccent();
            }
            case DANGER -> {
                c.fill(r, rad, Color.lerp(t.fieldFill(), Color.withAlpha(t.danger(), 0x30), hover));
                c.border(r, rad, c.hairline(), Color.lerp(t.cardBorder(), Color.withAlpha(t.danger(), 0x90), hover));
                return t.danger();
            }
            default -> {
                c.fill(r, rad, Color.lerp(t.fieldFill(), t.accentSoft(), hover));
                c.border(r, rad, c.hairline(), Color.lerp(t.cardBorder(), t.selectionBorder(), hover));
                return t.textPrimary();
            }
        }
    }

    /** Switch; k = 0 off .. 1 on. */
    public static void toggle(UiCanvas c, Theme t, Rect r, float k) {
        float h = r.h();
        c.fill(r, CornerRadii.of(h / 2f), Color.lerp(t.toggleOffTrack(), t.accent(), k));
        float knobR = h / 2f - h * 0.16f;
        float cx = r.x() + h / 2f + (r.w() - h) * k;
        c.circle(cx, r.centerY(), knobR, Color.lerp(t.toggleKnobOff(), t.knobOn(), k));
    }

    /** Horizontal slider; fraction 0..1. */
    public static void slider(UiCanvas c, Theme t, Rect track, float fraction, float hover) {
        float f = Math.max(0f, Math.min(1f, fraction));
        CornerRadii rad = CornerRadii.of(track.h() / 2f);
        c.fill(track, rad, t.toggleOffTrack());
        if (f > 0f) c.fill(track.x(), track.y(), Math.max(track.h(), track.w() * f), track.h(), rad, t.accent());
        float kr = track.h() * (0.95f + 0.25f * hover);
        c.circle(track.x() + track.w() * f, track.centerY(), kr, t.knobOn());
    }
}
