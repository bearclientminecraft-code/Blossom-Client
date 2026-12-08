package dev.blossom.visuals.hud.element;

import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.core.Smooth;

/** One movable HUD widget. w and h are the unscaled local size, measured in {@link #update}. */
public abstract class HudElement {
    public final String id;
    private final String nameRu, nameEn;
    public boolean enabled = true;
    public float scale = 1f;
    /** Center X and top Y as fractions of the screen; null = default position. */
    public Double fx, fy;
    public float w, h;
    /** Screen X of the element center in the last frame (set by the manager), for elements that mirror by side. */
    public float centerX = -1f;
    public final Smooth presence = new Smooth();
    public final Smooth extraY = new Smooth();

    protected HudElement(String id, String nameEn, String nameRu) { this.id = id; this.nameEn = nameEn; this.nameRu = nameRu; }

    public String name(boolean ru) { return ru ? nameRu : nameEn; }

    /** True when there is something to show (the editor shows every enabled element regardless). */
    public abstract boolean wantsDraw(HudFrame f);

    /** Advance animations and set w and h. */
    public abstract void update(HudFrame f);

    public abstract void draw(HudPainter p, HudFrame f);

    /** Default {fx, fy} for the scaled size (width, height). */
    public abstract double[] defaults(float scaledW, float scaledH, float sw, float sh);

    /** Slides below the vanilla boss bars when they would overlap. */
    public boolean avoidsBossBar() { return false; }
}
