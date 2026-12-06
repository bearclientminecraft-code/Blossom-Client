package dev.blossom.render.mc.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;

import dev.blossom.render.core.VertexCodec;

/**
 * Axis-aligned textured quads sharing one texture, color and mask setting.
 * Used for glyph runs (one quad per glyph, one batch per atlas page) and for texture draws.
 */
public final class QuadBatchState implements SimpleGuiElementRenderState {
    private static final int STRIDE = 8; // x0 y0 x1 y1 u0 v0 u1 v1

    private final RenderPipeline pipeline;
    private final TextureSetup textureSetup;
    private final ScreenRect scissor;
    private final int color;
    private final float nx, nz;
    private float[] quads = new float[STRIDE * 16];
    private int count;
    private float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;

    /** @param radius127 uniform corner radius 0..127 (VertexCodec.encodeRadius127); @param mask rounded mask enabled */
    public QuadBatchState(RenderPipeline pipeline, TextureSetup textureSetup, ScreenRect scissor, int color,
                          int radius127, boolean mask) {
        this.pipeline = pipeline;
        this.textureSetup = textureSetup;
        this.scissor = scissor;
        this.color = color;
        this.nx = VertexCodec.normalForByte(radius127);
        this.nz = VertexCodec.normalForByte(mask ? 1 : 0);
    }

    public void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        if (count * STRIDE + STRIDE > quads.length) quads = java.util.Arrays.copyOf(quads, quads.length * 2);
        int o = count++ * STRIDE;
        quads[o] = x0; quads[o + 1] = y0; quads[o + 2] = x1; quads[o + 3] = y1;
        quads[o + 4] = u0; quads[o + 5] = v0; quads[o + 6] = u1; quads[o + 7] = v1;
        minX = Math.min(minX, Math.min(x0, x1)); maxX = Math.max(maxX, Math.max(x0, x1));
        minY = Math.min(minY, Math.min(y0, y1)); maxY = Math.max(maxY, Math.max(y0, y1));
    }

    public int count() { return count; }

    @Override
    public void setupVertices(VertexConsumer v) {
        for (int q = 0; q < count; q++) {
            int o = q * STRIDE;
            float x0 = quads[o], y0 = quads[o + 1], x1 = quads[o + 2], y1 = quads[o + 3];
            float u0 = quads[o + 4], v0 = quads[o + 5], u1 = quads[o + 6], v1 = quads[o + 7];
            float hx = (x1 - x0) * 0.5f, hy = (y1 - y0) * 0.5f;
            int h8x = VertexCodec.encodeExtent(hx), h8y = VertexCodec.encodeExtent(hy);
            int lx = VertexCodec.encodeSignedExtent(hx), ly = VertexCodec.encodeSignedExtent(hy);
            corner(v, x0, y0, 0f, u0, v0, h8x, h8y, -lx, -ly);
            corner(v, x1, y0, 0f, u1, v0, h8x, h8y, lx, -ly);
            corner(v, x1, y1, 0f, u1, v1, h8x, h8y, lx, ly);
            corner(v, x0, y1, 0f, u0, v1, h8x, h8y, -lx, ly);
        }
    }

    private void corner(VertexConsumer v, float x, float y, float z, float u, float tv, int hx, int hy, int lx, int ly) {
        v.vertex(x, y, z).color(color).texture(u, tv).overlay(hx, hy).light(lx, ly).normal(nx, 0f, nz);
    }

    @Override public RenderPipeline pipeline() { return pipeline; }
    @Override public TextureSetup textureSetup() { return textureSetup; }
    @Override public ScreenRect scissorArea() { return scissor; }

    @Override
    public ScreenRect bounds() {
        if (count == 0) return null;
        int x = (int) Math.floor(minX), y = (int) Math.floor(minY);
        return new ScreenRect(x, y, (int) Math.ceil(maxX) - x, (int) Math.ceil(maxY) - y);
    }
}
