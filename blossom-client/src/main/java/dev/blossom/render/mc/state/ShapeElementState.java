package dev.blossom.render.mc.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;

import dev.blossom.render.core.VertexCodec;

/** One SDF shape quad. Vertex payload layout is documented in VertexCodec and shape.vsh. */
public final class ShapeElementState implements SimpleGuiElementRenderState {
    private final RenderPipeline pipeline;
    private final TextureSetup textureSetup;
    private final ScreenRect scissor;
    private final ScreenRect bounds;
    private final float[] pos;      // 4 corners, x,y (already in final GUI space)
    private final float[] local;    // 4 corners, local x,y
    private final int[] colors;     // 4 corners ARGB
    private final int halfX, halfY; // 1/8 px
    private final int uv2x, uv2y;
    private final float nx, ny, nz;

    public ShapeElementState(RenderPipeline pipeline, TextureSetup textureSetup, ScreenRect scissor, ScreenRect bounds,
                             float[] pos, float[] local, int[] colors, int halfX, int halfY,
                             int uv2x, int uv2y, int edgeByte, int softByte, int modeByte) {
        this.pipeline = pipeline;
        this.textureSetup = textureSetup;
        this.scissor = scissor;
        this.bounds = bounds;
        this.pos = pos;
        this.local = local;
        this.colors = colors;
        this.halfX = halfX;
        this.halfY = halfY;
        this.uv2x = uv2x;
        this.uv2y = uv2y;
        this.nx = VertexCodec.normalForByte(edgeByte);
        this.ny = VertexCodec.normalForByte(softByte);
        this.nz = VertexCodec.normalForByte(modeByte);
    }

    @Override
    public void setupVertices(VertexConsumer vertices) {
        for (int i = 0; i < 4; i++) {
            vertices.vertex(pos[2 * i], pos[2 * i + 1], 0f)
                .color(colors[i])
                .texture(local[2 * i], local[2 * i + 1])
                .overlay(halfX, halfY)
                .light(uv2x, uv2y)
                .normal(nx, ny, nz);
        }
    }

    @Override public RenderPipeline pipeline() { return pipeline; }
    @Override public TextureSetup textureSetup() { return textureSetup; }
    @Override public ScreenRect scissorArea() { return scissor; }
    @Override public ScreenRect bounds() { return bounds; }
}
