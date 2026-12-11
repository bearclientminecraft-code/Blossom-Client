package dev.blossom.render.mc;

import net.minecraft.util.Identifier;

/** World-render texture ids used by the ESP (Target ESP sprite + soft glow mask). */
public final class WorldTextures {
    private WorldTextures() {}

    public static final Identifier TARGET = Identifier.of(BlossomPipelines.NAMESPACE, "textures/world_render/target.png");
    public static final Identifier GLOW = Identifier.of(BlossomPipelines.NAMESPACE, "textures/world_render/glow.png");
}
