package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.i18n.Localization;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.theme.Appearance;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.RenderCore;

/**
 * Per-frame context handed to components: canvas, the resolved theme, localization, mouse position and animations
 * (durations are divided by the theme's animation speed; speed 0 = instant).
 * Theme and localization are replaced every frame, so a change of either applies to the whole GUI at once.
 */
public final class UiFrame {
    private final UiCanvas canvas;
    private Theme theme;
    private Localization loc;
    private float mouseX, mouseY;

    public UiFrame(UiCanvas canvas) { this.canvas = canvas; }

    public void update(float mouseX, float mouseY, Theme theme, Localization loc) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.theme = theme;
        this.loc = loc;
    }

    public UiCanvas canvas() { return canvas; }
    public Theme theme() { return theme; }
    public Localization loc() { return loc; }
    public float mouseX() { return mouseX; }
    public float mouseY() { return mouseY; }

    public boolean hovered(Rect r) { return r.contains(mouseX, mouseY); }

    public String tr(String key) { return loc.tr(key); }

    /** Key if known, otherwise the text itself (module names, plain labels). */
    public String trOr(String keyOrText) { return loc.trOr(keyOrText); }

    public String fmt(String key, Object... args) { return loc.format(key, args); }

    // ---- animations (RenderCore.animation, keyed per owner and name) ----
    /** First call starts at {@code target}; later changes of target animate. */
    public float anim(Object owner, String name, float target, float ms, Easing easing) {
        return RenderCore.get().animation().animate(new AnimKey(owner, name), target, scaled(ms), easing);
    }

    public float anim(Object owner, String name, boolean on, float ms, Easing easing) {
        return anim(owner, name, on ? 1f : 0f, ms, easing);
    }

    /** First call starts at {@code initial} and animates toward {@code target}. */
    public float animFrom(Object owner, String name, float initial, float target, float ms, Easing easing) {
        return RenderCore.get().animation().animateFrom(new AnimKey(owner, name), initial, target, scaled(ms), easing);
    }

    /** Every UI animation goes through here, so the Animation Speed setting reaches all of them without touching the effects. */
    private float scaled(float ms) { return Appearance.scaleMs(ms, theme.animationSpeed()); }
}
