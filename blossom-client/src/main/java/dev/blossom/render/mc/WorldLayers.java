package dev.blossom.render.mc;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;

/** RenderLayers wrapping the world pipelines (1.21.11: RenderLayer.of(name, RenderSetup)). Depth-tested vs through-walls. */
public final class WorldLayers {
    private WorldLayers() {}

    public static final RenderLayer QUADS_DEPTH = RenderLayer.of("blossom_world_quads_depth",
        RenderSetup.builder(BlossomPipelines.WORLD_QUADS_DEPTH).build());

    public static final RenderLayer QUADS_NO_DEPTH = RenderLayer.of("blossom_world_quads_no_depth",
        RenderSetup.builder(BlossomPipelines.WORLD_QUADS_NO_DEPTH).build());
}
