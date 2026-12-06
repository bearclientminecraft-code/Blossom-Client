package dev.blossom.render.mc;

import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.ShapeSpec;
import dev.blossom.render.core.VertexCodec;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/**
 * 2D facade. Usage per frame/screen: {@code r.begin(context); ...draw...; r.end();}.
 * Everything is extracted into Minecraft's GuiRenderState (deferred drawing); nothing is drawn immediately.
 * Coordinates are GUI-scaled pixels. Render thread only. Pose matrices with rotation are not supported
 * for textures/text (translation and scale are); use ShapeSpec.rotation for rotated shapes.
 */
public final class Render2D {
    private static final int MAX_CLIP = 32;

    private final RenderCore core;
    private final ShapeSpec spec = new ShapeSpec();
    private final Vector2f tmp = new Vector2f();
    private final ScreenRect[] clips = new ScreenRect[MAX_CLIP];
    private int clipDepth;
    private DrawContext ctx;

    Render2D(RenderCore core) { this.core = core; }

    // ---- frame ----
    public void begin(DrawContext context) {
        com.mojang.blaze3d.systems.RenderSystem.assertOnRenderThread();
        this.ctx = context;
        this.clipDepth = 0;
        core.beginFrame(context);
    }

    public void end() {
        if (clipDepth != 0) BlossomLog.LOG.warn("Render2D.end() with {} unbalanced clip(s)", clipDepth);
        clipDepth = 0;
        ctx = null;
    }

    DrawContext context() {
        if (ctx == null) throw new IllegalStateException("Render2D.begin(DrawContext) was not called");
        return ctx;
    }

    void add(SimpleGuiElementRenderState state) { GpuCompat.addElement(context(), state); }

    /** Applies the context's current pose (translation/scale) to a point; writes into out[idx], out[idx+1]. */
    void transform(float x, float y, float[] out, int idx) {
        Matrix3x2f pose = context().getMatrices();
        pose.transformPosition(x, y, tmp);
        out[idx] = tmp.x;
        out[idx + 1] = tmp.y;
    }

    ScreenRect scissor() { return clipDepth == 0 ? null : clips[clipDepth - 1]; }

    // ---- clipping (axis-aligned, GPU scissor, exact) ----
    public void pushClip(float x, float y, float w, float h) {
        if (clipDepth >= MAX_CLIP) throw new IllegalStateException("clip stack overflow");
        float[] p = new float[4];
        transform(x, y, p, 0);
        transform(x + w, y + h, p, 2);
        int x0 = (int) Math.floor(Math.min(p[0], p[2])), y0 = (int) Math.floor(Math.min(p[1], p[3]));
        int x1 = (int) Math.ceil(Math.max(p[0], p[2])), y1 = (int) Math.ceil(Math.max(p[1], p[3]));
        ScreenRect parent = scissor();
        if (parent != null) {
            x0 = Math.max(x0, parent.getLeft()); y0 = Math.max(y0, parent.getTop());
            x1 = Math.min(x1, parent.getRight()); y1 = Math.min(y1, parent.getBottom());
        }
        clips[clipDepth++] = new ScreenRect(x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0));
    }

    public void popClip() {
        if (clipDepth == 0) throw new IllegalStateException("clip stack underflow");
        clips[--clipDepth] = null;
    }

    // ---- shapes ----
    /** Returns the shared, reset spec. Fill it and call {@link #submit(ShapeSpec)}. */
    public ShapeSpec shape() { return spec.reset(); }

    public void submit(ShapeSpec s) { core.shapes().submit(this, s); }

    public void rect(float x, float y, float w, float h, int color) {
        submit(shape().bounds(x, y, w, h).color(color));
    }

    public void roundRect(float x, float y, float w, float h, float radius, int color) {
        submit(shape().bounds(x, y, w, h).radius(radius).color(color));
    }

    public void roundRect(float x, float y, float w, float h, CornerRadii radii, int color) {
        submit(shape().bounds(x, y, w, h).radii(radii).color(color));
    }

    public void gradientRect(float x, float y, float w, float h, CornerRadii radii, int from, int to, float angleDeg) {
        submit(shape().bounds(x, y, w, h).radii(radii).gradient(from, to, angleDeg));
    }

    public void cornerGradientRect(float x, float y, float w, float h, CornerRadii radii, int tl, int tr, int br, int bl) {
        submit(shape().bounds(x, y, w, h).radii(radii).corners(tl, tr, br, bl));
    }

    /** Border drawn inside the rect edge. */
    public void border(float x, float y, float w, float h, CornerRadii radii, float width, int color) {
        submit(shape().bounds(x, y, w, h).radii(radii).mode(VertexCodec.MODE_BORDER).edge(width).color(color));
    }

    public void rotatedRoundRect(float x, float y, float w, float h, float radius, float rotationRad, int color) {
        submit(shape().bounds(x, y, w, h).radius(radius).rotation(rotationRad).color(color));
    }

    public void circle(float cx, float cy, float r, int color) {
        submit(shape().bounds(cx - r, cy - r, r * 2f, r * 2f).radius(r).color(color));
    }

    public void ring(float cx, float cy, float r, float width, int color) {
        submit(shape().bounds(cx - r, cy - r, r * 2f, r * 2f).radius(r).mode(VertexCodec.MODE_BORDER).edge(width).color(color));
    }

    /** Arc ring. Angles in degrees; 0 = +x (right), increasing clockwise on screen. Flat caps. */
    public void arc(float cx, float cy, float r, float thickness, float startDeg, float sweepDeg, int color) {
        submit(shape().bounds(cx - r, cy - r, r * 2f, r * 2f).mode(VertexCodec.MODE_ARC).edge(thickness)
            .arc((float) Math.toRadians(startDeg), (float) Math.toRadians(sweepDeg)).color(color));
    }

    /** Line with round caps, drawn as a rotated pill. Thickness in px. */
    public void line(float x1, float y1, float x2, float y2, float thickness, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy) + thickness;
        float cx = (x1 + x2) * 0.5f, cy = (y1 + y2) * 0.5f;
        submit(shape().bounds(cx - len * 0.5f, cy - thickness * 0.5f, len, thickness)
            .radius(thickness * 0.5f).rotation((float) Math.atan2(dy, dx)).color(color));
    }

    // ---- effects ----
    public void shadow(float x, float y, float w, float h, CornerRadii radii, float blur, float offX, float offY, int color) {
        core.shadows().shadow(this, x, y, w, h, radii, blur, offX, offY, color);
    }

    public void glow(float x, float y, float w, float h, CornerRadii radii, float radius, int color) {
        core.shadows().glow(this, x, y, w, h, radii, radius, color);
    }

    /**
     * Frosted glass panel. Samples the blurred scene that existed BEFORE GUI drawing (world or panorama),
     * not other GUI elements. Falls back to a translucent tinted fill when blur/glass is disabled.
     */
    public void glass(float x, float y, float w, float h, CornerRadii radii, int tint) {
        glass(x, y, w, h, radii, tint, 1f);
    }

    /** Same as above; {@code opacity} (0..1) fades the whole panel toward the scene behind it (menu open animation). */
    public void glass(float x, float y, float w, float h, CornerRadii radii, int tint, float opacity) {
        if (!core.settings().glassActive() || core.blur().ensure() == null) {
            int a = Math.max(Color.a(tint), 150);
            submit(shape().bounds(x, y, w, h).radii(radii).color(Color.mulAlpha(Color.withAlpha(tint, a), opacity)));
            return;
        }
        ShapeSpec s = shape().bounds(x, y, w, h).radii(radii).color(tint);
        s.glass = true;
        s.glassOpacity = opacity;
        submit(s);
    }

    // ---- textures & text ----
    public void texture(Identifier id, float x, float y, float w, float h, int tint) {
        core.textures().draw(this, id, x, y, w, h, 0f, 0f, 1f, 1f, tint, 0f);
    }

    public void textureRounded(Identifier id, float x, float y, float w, float h, float radius, int tint) {
        core.textures().draw(this, id, x, y, w, h, 0f, 0f, 1f, 1f, tint, radius);
    }

    public void textureRegion(Identifier id, float x, float y, float w, float h,
                              float u0, float v0, float u1, float v1, int tint, float radius) {
        core.textures().draw(this, id, x, y, w, h, u0, v0, u1, v1, tint, radius);
    }

    public RenderCore core() { return core; }
}
