package dev.blossom.render.mc;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RenderLayers wrapping the world pipelines (1.21.11: RenderLayer.of(name, RenderSetup)). Depth-tested vs through-walls.
 * RenderLayer.of is package-private in yarn 1.21.11: opened by blossom_render.accesswidener.
 */
public final class WorldLayers {
    private WorldLayers() {}

    public static final RenderLayer QUADS_DEPTH = RenderLayer.of("blossom_world_quads_depth",
        RenderSetup.builder(BlossomPipelines.WORLD_QUADS_DEPTH).build());

    public static final RenderLayer QUADS_NO_DEPTH = RenderLayer.of("blossom_world_quads_no_depth",
        RenderSetup.builder(BlossomPipelines.WORLD_QUADS_NO_DEPTH).build());

    /** Visuals: animated block overlay (fill + outline ribbons). */
    public static final RenderLayer WORLD_FX = RenderLayer.of("blossom_world_fx",
        RenderSetup.builder(BlossomPipelines.WORLD_FX).build());

    /** Visuals: shader sky cube. */
    public static final RenderLayer SKY = RenderLayer.of("blossom_sky",
        RenderSetup.builder(BlossomPipelines.SKY).build());

    /**
     * Textured world layers (Target ESP sprites/glow): one depth/no-depth pair per texture, created lazily and
     * cached. 1.21.11 names the texture attachment {@code RenderSetup.builder(pipeline).texture("Sampler0", Identifier)}.
     */
    private static final Map<Identifier, RenderLayer[]> TEXTURED = new ConcurrentHashMap<>();

    public static RenderLayer textured(Identifier texture, boolean depthTested) {
        RenderLayer[] pair = TEXTURED.computeIfAbsent(texture, id -> new RenderLayer[]{
            RenderLayer.of("blossom_world_tex_depth", RenderSetup.builder(BlossomPipelines.WORLD_TEX_DEPTH).texture("Sampler0", id).build()),
            RenderLayer.of("blossom_world_tex_no_depth", RenderSetup.builder(BlossomPipelines.WORLD_TEX_NO_DEPTH).texture("Sampler0", id).build())
        });
        return depthTested ? pair[0] : pair[1];
    }
}
