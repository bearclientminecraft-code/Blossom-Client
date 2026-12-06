package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.GlyphGeometry;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.VertexCodec;
import dev.blossom.client.gui.layout.TextFit;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.TextRenderer;
import dev.blossom.render.mc.text.FontStyle;
import net.minecraft.client.MinecraftClient;

/**
 * Thin drawing facade over Render2D/TextRenderer for GUI components: applies a global alpha stack to every
 * color and gives text helpers that center by glyph geometry. It owns no GPU resources.
 * Render thread only, between Render2D.begin() and end().
 */
public final class UiCanvas {
    public static final String FONT_UI = TextRenderer.DEFAULT_FAMILY;   // Inter
    public static final String FONT_LOGO = "Blacksword";                 // decorative 'B' only

    private static final int MAX_ALPHA_DEPTH = 8;

    private final Render2D r;
    private final TextRenderer text;
    private final float[] alphaStack = new float[MAX_ALPHA_DEPTH];
    private int alphaDepth;
    private float alpha = 1f;
    private int clipDepth;

    public UiCanvas(Render2D r, TextRenderer text) {
        this.r = r;
        this.text = text;
    }

    // ---- alpha ----
    /** Starts a frame with the given base alpha and an empty stack. */
    public void beginFrame(float baseAlpha) {
        alphaDepth = 0;
        clipDepth = 0;
        alpha = clamp01(baseAlpha);
    }

    public void pushAlpha(float a) {
        if (alphaDepth >= MAX_ALPHA_DEPTH) throw new IllegalStateException("alpha stack overflow");
        alphaStack[alphaDepth++] = alpha;
        alpha *= clamp01(a);
    }

    public void popAlpha() {
        if (alphaDepth == 0) throw new IllegalStateException("alpha stack underflow");
        alpha = alphaStack[--alphaDepth];
    }

    public float alpha() { return alpha; }

    private int c(int color) { return Color.mulAlpha(color, alpha); }

    private static float clamp01(float v) { return v < 0f ? 0f : Math.min(v, 1f); }

    // ---- metrics ----
    /** One physical pixel in GUI units, for hairlines (never below 0.25: the border encoding step). */
    public float hairline() {
        double s = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return (float) Math.max(0.25, 1.0 / Math.max(1.0, s));
    }

    // ---- shapes ----
    public void shadow(Rect b, CornerRadii radii, float blur, float offX, float offY, int color) {
        r.shadow(b.x(), b.y(), b.w(), b.h(), radii, blur, offX, offY, c(color));
    }

    public void fill(Rect b, CornerRadii radii, int color) {
        r.roundRect(b.x(), b.y(), b.w(), b.h(), radii, c(color));
    }

    public void fill(float x, float y, float w, float h, CornerRadii radii, int color) {
        r.roundRect(x, y, w, h, radii, c(color));
    }

    public void border(Rect b, CornerRadii radii, float width, int color) {
        r.border(b.x(), b.y(), b.w(), b.h(), radii, width, c(color));
    }

    /** Frosted panel; the global alpha fades the glass itself, so the open animation never swaps it for a flat fill. */
    public void glass(Rect b, CornerRadii radii, int tint) {
        r.glass(b.x(), b.y(), b.w(), b.h(), radii, tint, alpha);
    }

    public void hLine(float x, float y, float w, float thickness, int color) { r.rect(x, y, w, thickness, c(color)); }

    public void vLine(float x, float y, float h, float thickness, int color) { r.rect(x, y, thickness, h, c(color)); }

    public void circle(float cx, float cy, float radius, int color) { r.circle(cx, cy, radius, c(color)); }

    public void ring(float cx, float cy, float radius, float width, int color) { r.ring(cx, cy, radius, width, c(color)); }

    public void line(float x1, float y1, float x2, float y2, float thickness, int color) {
        r.line(x1, y1, x2, y2, thickness, c(color));
    }

    public void gradient(Rect b, CornerRadii radii, int from, int to, float angleDeg) {
        r.gradientRect(b.x(), b.y(), b.w(), b.h(), radii, c(from), c(to), angleDeg);
    }

    /** Fill with one color per corner (TL, TR, BR, BL); the GPU interpolates. */
    public void cornerGradient(Rect b, CornerRadii radii, int tl, int tr, int br, int bl) {
        r.cornerGradientRect(b.x(), b.y(), b.w(), b.h(), radii, c(tl), c(tr), c(br), c(bl));
    }

    /** Border with one color per corner (TL, TR, BR, BL). */
    public void gradientBorder(Rect b, CornerRadii radii, float width, int tl, int tr, int br, int bl) {
        r.submit(r.shape().bounds(b.x(), b.y(), b.w(), b.h()).radii(radii).mode(VertexCodec.MODE_BORDER)
            .edge(width).corners(c(tl), c(tr), c(br), c(bl)));
    }

    /** Arc ring; degrees, 0 = right, increasing clockwise on screen. */
    public void arc(float cx, float cy, float radius, float thickness, float startDeg, float sweepDeg, int color) {
        r.arc(cx, cy, radius, thickness, startDeg, sweepDeg, c(color));
    }

    public void rotatedRoundRect(float x, float y, float w, float h, float radius, float rotationRad, int color) {
        r.rotatedRoundRect(x, y, w, h, radius, rotationRad, c(color));
    }

    // ---- clipping ----
    public void pushClip(Rect b) {
        r.pushClip(b.x(), b.y(), b.w(), b.h());
        clipDepth++;
    }

    public void pushClip(float x, float y, float w, float h) {
        r.pushClip(x, y, Math.max(0f, w), Math.max(0f, h));
        clipDepth++;
    }

    public void popClip() {
        r.popClip();
        clipDepth--;
    }

    // ---- text ----
    /** Draws UI-font text; y is the top of the line box. Returns the width. */
    public float text(String s, float x, float y, float size, int color, FontStyle style) {
        return text.draw(r, FONT_UI, s, x, y, size, c(color), style, false);
    }

    public float text(String family, String s, float x, float y, float size, int color, FontStyle style) {
        return text.draw(r, family, s, x, y, size, c(color), style, false);
    }

    /** UI-font text whose capital-letter center sits on centerY. */
    public float textMid(String s, float x, float centerY, float size, int color, FontStyle style) {
        float top = centerY + GlyphGeometry.INTER_CAP_CENTER_EM * size - text.ascent(FONT_UI, size, style);
        return text.draw(r, FONT_UI, s, x, top, size, c(color), style, false);
    }

    /** UI-font text centered horizontally and vertically (by capital-letter center) in a rectangle. */
    public void textCentered(String s, Rect b, float size, int color, FontStyle style) {
        float w = width(s, size, style);
        textMid(s, b.centerX() - w / 2f, b.centerY(), size, color, style);
    }

    /** The text shortened with an ellipsis so it fits maxWidth. */
    public String fit(String s, float size, FontStyle style, float maxWidth) {
        return TextFit.ellipsize(s, maxWidth, t -> width(t, size, style));
    }

    public float width(String s, float size, FontStyle style) { return text.width(FONT_UI, s, size, style); }

    public float width(String family, String s, float size, FontStyle style) { return text.width(family, s, size, style); }

    public float ascent(String family, float size, FontStyle style) { return text.ascent(family, size, style); }

    public float lineHeight(String family, float size, FontStyle style) { return text.lineHeight(family, size, style); }
}
