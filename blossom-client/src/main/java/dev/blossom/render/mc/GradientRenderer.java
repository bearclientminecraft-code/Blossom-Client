package dev.blossom.render.mc;

import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;

/** Gradient surfaces. Gradients are per-corner vertex colors interpolated by the GPU: no extra cost over a flat shape. */
public final class GradientRenderer {
    GradientRenderer() {}

    public void linear(Render2D r, float x, float y, float w, float h, CornerRadii radii, int from, int to, float angleDeg) {
        r.gradientRect(x, y, w, h, radii, from, to, angleDeg);
    }

    public void fourCorner(Render2D r, float x, float y, float w, float h, CornerRadii radii, int tl, int tr, int br, int bl) {
        r.cornerGradientRect(x, y, w, h, radii, tl, tr, br, bl);
    }

    /** Vertical fade from the color to transparent, e.g. a scrim over content. */
    public void fadeDown(Render2D r, float x, float y, float w, float h, int color) {
        r.gradientRect(x, y, w, h, CornerRadii.ZERO, color, Color.withAlpha(color, 0), 90f);
    }
}
