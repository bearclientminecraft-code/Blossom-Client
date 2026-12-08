package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Color;

/** Immutable {@link Theme} computed from a surface and a palette. All derivation rules live here. */
public final class ResolvedTheme implements Theme {
    private final VisualSurface s;
    private final AccentPalette p;
    private final int accentText, onAccent, selection, selectionBorder, hover, accentSoft, highlightStrong;
    private final int windowFlat, glassTint, sidebar, card, cardHover, fieldFill, sunken;
    private final float cornerScale, speed;

    /** Neutral appearance (opacity 100%, corners x1, speed x1): what the plain Visual Theme looks like. */
    public ResolvedTheme(VisualSurface surface, AccentPalette palette) {
        this(surface, palette, 1f, 1f, 1f);
    }

    /**
     * @param panelOpacity 0.4..1 multiplier of the alpha of the SURFACES only (window, glass tint, sidebar, cards,
     *                     fields, recessed areas). Text, icons, toggles and accent colors keep their alpha.
     */
    public ResolvedTheme(VisualSurface surface, AccentPalette palette, float panelOpacity, float cornerScale, float animationSpeed) {
        this.s = surface;
        this.p = palette;
        float k = Math.max(0f, Math.min(1f, panelOpacity));
        float kc = (float) Math.sqrt(k);   // cards/fields are already faint overlays: they fade more gently
        this.windowFlat = Color.mulAlpha(s.windowFlat(), k);
        this.glassTint = Color.mulAlpha(s.glassTint(), k);
        this.sidebar = Color.mulAlpha(s.sidebar(), k);
        this.card = Color.mulAlpha(s.card(), kc);
        this.cardHover = Color.mulAlpha(s.cardHover(), kc);
        this.fieldFill = Color.mulAlpha(s.fieldFill(), kc);
        this.sunken = Color.mulAlpha(s.sunken(), kc);
        this.cornerScale = Math.max(0f, cornerScale);
        this.speed = Float.isFinite(animationSpeed) && animationSpeed >= 0f ? animationSpeed : 1f;   // 0 = animations off
        this.accentText = Contrast.ensure(p.accent(), s.base(), 4.5);
        this.highlightStrong = Contrast.ensure(p.highlight(), s.base(), 3.0);
        this.onAccent = Contrast.onColor(p.accent());
        this.selection = Color.withAlpha(p.secondary(), s.selectionAlpha());
        this.selectionBorder = Color.withAlpha(p.accent(), 0x58);
        this.hover = Color.withAlpha(p.accent(), 0x18);
        this.accentSoft = Color.withAlpha(p.accent(), 0x26);
    }

    @Override public float glassAmount() { return s.glass(); }
    @Override public float radiusScale() { return s.radiusScale() * cornerScale; }
    @Override public float animationSpeed() { return speed; }
    @Override public int windowFlat() { return windowFlat; }
    @Override public int glassTint() { return glassTint; }
    @Override public int sidebarSurface() { return sidebar; }
    @Override public int divider() { return s.divider(); }
    @Override public int windowBorder() { return s.windowBorder(); }
    @Override public int shadow() { return s.shadow(); }
    @Override public int card() { return card; }
    @Override public int cardHover() { return cardHover; }
    @Override public int cardBorder() { return s.cardBorder(); }
    @Override public int fieldFill() { return fieldFill; }
    @Override public int sunken() { return sunken; }
    @Override public int textPrimary() { return s.textPrimary(); }
    @Override public int textSecondary() { return s.textSecondary(); }
    @Override public int textMuted() { return s.textMuted(); }
    @Override public int toggleOffTrack() { return s.toggleOffTrack(); }
    @Override public int toggleKnobOff() { return s.toggleKnobOff(); }
    @Override public int danger() { return s.danger(); }

    @Override public int accent() { return p.accent(); }
    @Override public int accentText() { return accentText; }
    @Override public int accentSoft() { return accentSoft; }
    @Override public int onAccent() { return onAccent; }
    @Override public int knobOn() { return 0xFFFFFFFF; }
    @Override public int selection() { return selection; }
    @Override public int selectionBorder() { return selectionBorder; }
    @Override public int hover() { return hover; }
    @Override public int highlight() { return p.highlight(); }
    @Override public int highlightStrong() { return highlightStrong; }
    @Override public int secondary() { return p.secondary(); }
    @Override public int background() { return p.background(); }
    @Override public int lightAccent() { return p.lightAccent(); }
}
