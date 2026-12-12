package dev.blossom.render.mc;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/** All custom RenderPipelines. RenderPipelines.register is private in 1.21.11, so they compile lazily on first use. */
public final class BlossomPipelines {
    private BlossomPipelines() {}

    public static final String NAMESPACE = "blossom_render";

    /** Shared vertex layout for shape and textured pipelines (fields repurposed, see VertexCodec). */
    public static final VertexFormat UI_FORMAT = VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;

    public static final RenderPipeline SHAPE = (
        guiBase()
            .withLocation(id("pipeline/shape"))
            .withVertexShader(id("core/shape"))
            .withFragmentShader(id("core/shape"))
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(UI_FORMAT, VertexFormat.DrawMode.QUADS)
            .build());

    public static final RenderPipeline GLASS = (
        guiBase()
            .withLocation(id("pipeline/glass"))
            .withVertexShader(id("core/shape"))
            .withFragmentShader(id("core/glass"))
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(UI_FORMAT, VertexFormat.DrawMode.QUADS)
            .build());

    public static final RenderPipeline TEXTURED = (
        guiBase()
            .withLocation(id("pipeline/textured"))
            .withVertexShader(id("core/textured"))
            .withFragmentShader(id("core/textured"))
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(UI_FORMAT, VertexFormat.DrawMode.QUADS)
            .build());

    public static final RenderPipeline BLUR_DOWN = blur("blur_down");
    public static final RenderPipeline BLUR_UP = blur("blur_up");

    // World pipelines reuse vanilla's position_color shaders: only depth behaviour differs.
    public static final RenderPipeline WORLD_QUADS_DEPTH = worldQuads("world_quads_depth", DepthTestFunction.LEQUAL_DEPTH_TEST);
    public static final RenderPipeline WORLD_QUADS_NO_DEPTH = worldQuads("world_quads_no_depth", DepthTestFunction.NO_DEPTH_TEST);

    /**
     * Visuals: animated world effects (Block Overlay fill/outline). Depth-tested, no depth write. Uses UI_FORMAT with
     * repurposed fields, see dev.blossom.visuals.render.FxVertex.
     */
    public static final RenderPipeline WORLD_FX = fx("world_fx", "core/world_fx", DepthTestFunction.LEQUAL_DEPTH_TEST);

    /**
     * Visuals: shader sky (Ambience). The vertex shader pins the sky cube to the far plane, so with LEQUAL it only
     * covers pixels where nothing has been drawn yet (the vanilla sky), never terrain.
     */
    public static final RenderPipeline SKY = fx("sky", "core/sky", DepthTestFunction.LEQUAL_DEPTH_TEST);

    /** Forces class initialization (and therefore registration). Idempotent. */
    public static void init() {}

    /** DynamicTransforms + Projection, exactly what vanilla's (private) GUI snippet declares. */
    private static RenderPipeline.Builder guiBase() {
        return RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER);
    }

    private static RenderPipeline blur(String name) {
        return (
            RenderPipeline.builder()
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/blur"))
                .withFragmentShader(id("core/" + name))
                .withSampler("InSampler")
                .withUniform("BlurInfo", UniformType.UNIFORM_BUFFER)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .build());
    }

    /**
     * Nursultan Target ESP blending: glBlendFunc(SRC_ALPHA, ONE), no depth test, no culling. UNVERIFIED for 1.21.11:
     * {@code new BlendFunction(SourceFactor, DestFactor)}, {@code SourceFactor.SRC_ALPHA}, {@code DestFactor.ONE}.
     */
    private static final BlendFunction ADDITIVE = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);

    /** Additive colored quads (Circle ESP). */
    public static final RenderPipeline WORLD_ADD_COLOR = (
        guiBase()
            .withLocation(id("pipeline/world_add_color"))
            .withVertexShader(Identifier.ofVanilla("core/position_color"))
            .withFragmentShader(Identifier.ofVanilla("core/position_color"))
            .withBlend(ADDITIVE)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
            .build());

    /**
     * Additive textured quads (Spirits and Square sprites). UNVERIFIED for 1.21.11: the vanilla {@code core/position_tex_color}
     * shader id, {@code VertexFormats.POSITION_TEXTURE_COLOR} and {@code RenderPipeline.Builder.withSampler("Sampler0")}.
     */
    public static final RenderPipeline WORLD_ADD_TEX = (
        guiBase()
            .withLocation(id("pipeline/world_add_tex"))
            .withVertexShader(Identifier.ofVanilla("core/position_tex_color"))
            .withFragmentShader(Identifier.ofVanilla("core/position_tex_color"))
            .withSampler("Sampler0")
            .withBlend(ADDITIVE)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
            .build());

    private static RenderPipeline worldQuads(String name, DepthTestFunction depth) {
        return (
            guiBase()
                .withLocation(id("pipeline/" + name))
                .withVertexShader(Identifier.ofVanilla("core/position_color"))
                .withFragmentShader(Identifier.ofVanilla("core/position_color"))
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                .build());
    }

    private static RenderPipeline fx(String name, String shader, DepthTestFunction depth) {
        return (
            guiBase()
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id(shader))
                .withFragmentShader(id(shader))
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(UI_FORMAT, VertexFormat.DrawMode.QUADS)
                .build());
    }

    private static Identifier id(String path) { return Identifier.of(NAMESPACE, path); }
}
