package dev.blossom.render.mc;
import dev.blossom.render.core.*; import net.minecraft.client.gui.DrawContext;
public final class Render2D {
    public static int shapes, glass, clipDepth, maxClip; public static final java.util.List<float[]> circles = new java.util.ArrayList<>();
    /** Optional recording of what was drawn (kind, bounding box, color); off by default, switched on by individual checks. */
    public record Op(String kind, float x, float y, float w, float h, int color) {}
    public static boolean rec; public static final java.util.List<Op> ops = new java.util.ArrayList<>();
    static void rec(String k, float x, float y, float w, float h, int c) { if (rec) ops.add(new Op(k, x, y, w, h, c)); }
    static void chk(float... v) { for (float f : v) if (!Float.isFinite(f)) throw new IllegalStateException("non-finite geometry"); }
    public void begin(DrawContext c) { clipDepth = 0; } public void end() { if (clipDepth != 0) throw new IllegalStateException("unbalanced clip " + clipDepth); }
    public void pushClip(float x, float y, float w, float h) { chk(x, y, w, h); clipDepth++; maxClip = Math.max(maxClip, clipDepth); }
    public void popClip() { if (clipDepth == 0) throw new IllegalStateException("clip underflow"); clipDepth--; }
    private final ShapeSpec spec = new ShapeSpec();
    public ShapeSpec shape() { return spec.reset(); } public void submit(ShapeSpec s) { chk(s.x, s.y, s.w, s.h); shapes++; }
    public void rect(float x, float y, float w, float h, int c) { chk(x, y, w, h); shapes++; }
    public void roundRect(float x, float y, float w, float h, CornerRadii r, int c) { chk(x, y, w, h); shapes++; rec("fill", x, y, w, h, c); }
    public void gradientRect(float x, float y, float w, float h, CornerRadii r, int a, int b, float ang) { chk(x, y, w, h); shapes++; }
    public void cornerGradientRect(float x, float y, float w, float h, CornerRadii r, int a, int b, int c, int d) { chk(x, y, w, h); shapes++; }
    public void border(float x, float y, float w, float h, CornerRadii r, float width, int c) { chk(x, y, w, h, width); shapes++; rec("border", x, y, w, h, c); }
    public void rotatedRoundRect(float x, float y, float w, float h, float radius, float rot, int c) { chk(x, y, w, h); shapes++; }
    public void circle(float cx, float cy, float r, int c) { chk(cx, cy, r); shapes++; rec("circle", cx - r, cy - r, 2 * r, 2 * r, c); }
    public void ring(float cx, float cy, float r, float w, int c) { chk(cx, cy, r, w); shapes++; rec("ring", cx - r, cy - r, 2 * r, 2 * r, c); }
    public void arc(float cx, float cy, float r, float t, float s, float sw, int c) { chk(cx, cy, r, t); shapes++; }
    public void line(float a, float b, float c, float d, float t, int col) { chk(a, b, c, d, t); shapes++; rec("line", Math.min(a, c), Math.min(b, d), Math.abs(c - a), Math.abs(d - b), col); }
    public void shadow(float x, float y, float w, float h, CornerRadii r, float blur, float ox, float oy, int c) { chk(x, y, w, h); shapes++; }
    public static float lastGlassOpacity = 1f, minGlassOpacity = 1f;
    public void glass(float x, float y, float w, float h, CornerRadii r, int tint) { glass(x, y, w, h, r, tint, 1f); }
    public void glass(float x, float y, float w, float h, CornerRadii r, int tint, float opacity) { chk(x, y, w, h, opacity); lastGlassOpacity = opacity; minGlassOpacity = Math.min(minGlassOpacity, opacity); glass++; shapes++; rec("glass", x, y, w, h, tint); }
}
