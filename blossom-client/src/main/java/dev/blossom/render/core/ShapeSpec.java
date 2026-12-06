package dev.blossom.render.core;

/**
 * Mutable description of one SDF shape. Render2D hands out a single reused instance
 * (call reset() semantics via Render2D.shape()), so building shapes does not allocate.
 */
public final class ShapeSpec {
    public int mode = VertexCodec.MODE_FILL;
    public float x, y, w, h;
    public float tl, tr, br, bl;
    public final int[] colors = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF}; // TL TR BR BL
    public boolean gradient;
    public int gradFrom, gradTo;
    public float gradAngleDeg;
    public float rotation;      // radians, around the shape center
    public float edgeWidth;     // border width / arc thickness, px
    public float softness;      // soft shadow / glow extent, px
    public float arcStart, arcSweep; // radians
    public boolean glass;
    public float glassOpacity = 1f;   // 0..1, only used when glass is true

    public ShapeSpec reset() {
        mode = VertexCodec.MODE_FILL;
        x = y = w = h = 0f;
        tl = tr = br = bl = 0f;
        java.util.Arrays.fill(colors, 0xFFFFFFFF);
        gradient = false;
        rotation = edgeWidth = softness = arcStart = arcSweep = 0f;
        gradAngleDeg = 0f;
        glass = false;
        glassOpacity = 1f;
        return this;
    }

    public ShapeSpec bounds(float x, float y, float w, float h) { this.x = x; this.y = y; this.w = w; this.h = h; return this; }
    public ShapeSpec radius(float r) { tl = tr = br = bl = r; return this; }
    public ShapeSpec radii(CornerRadii r) { tl = r.tl(); tr = r.tr(); br = r.br(); bl = r.bl(); return this; }
    public ShapeSpec color(int c) { colors[0] = colors[1] = colors[2] = colors[3] = c; gradient = false; return this; }
    public ShapeSpec corners(int tl, int tr, int br, int bl) { colors[0] = tl; colors[1] = tr; colors[2] = br; colors[3] = bl; gradient = false; return this; }
    public ShapeSpec gradient(int from, int to, float angleDeg) { gradient = true; gradFrom = from; gradTo = to; gradAngleDeg = angleDeg; return this; }
    public ShapeSpec mode(int m) { mode = m; return this; }
    public ShapeSpec rotation(float rad) { rotation = rad; return this; }
    public ShapeSpec edge(float px) { edgeWidth = px; return this; }
    public ShapeSpec soft(float px) { softness = px; return this; }
    public ShapeSpec arc(float startRad, float sweepRad) { arcStart = startRad; arcSweep = sweepRad; return this; }
}
