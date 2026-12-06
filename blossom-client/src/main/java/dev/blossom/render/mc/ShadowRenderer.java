package dev.blossom.render.mc;

import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.ShapeSpec;
import dev.blossom.render.core.VertexCodec;

/**
 * Soft shadows and glow, evaluated analytically from the SDF in the fragment shader (smoothstep
 * falloff, not a true Gaussian). No framebuffer and no blur pass. Each is disabled individually via RenderSettings.
 */
public final class ShadowRenderer {
    private final RenderCore core;

    ShadowRenderer(RenderCore core) { this.core = core; }

    /** Draw BEFORE the shape casting it. {@code blur} is the falloff half-width in px (max 63.5). */
    public void shadow(Render2D r, float x, float y, float w, float h, CornerRadii radii,
                       float blur, float offX, float offY, int color) {
        if (!core.settings().shadows()) return;
        r.submit(r.shape().bounds(x + offX, y + offY, w, h).radii(radii).color(color)
            .mode(VertexCodec.MODE_SOFT).soft(blur));
    }

    /** Glow around a shape; the shape's own area is cut out so translucent shapes stay clean. */
    public void glow(Render2D r, float x, float y, float w, float h, CornerRadii radii, float radius, int color) {
        if (!core.settings().glow()) return;
        r.submit(r.shape().bounds(x, y, w, h).radii(radii).color(color)
            .mode(VertexCodec.MODE_SOFT_CUTOUT).soft(radius));
    }
}
