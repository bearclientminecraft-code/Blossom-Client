package dev.blossom.visuals.render;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Writes one vertex of the Visuals FX format (BlossomPipelines.UI_FORMAT = POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL)
 * with repurposed fields, mirrored in shaders/core/world_fx.vsh and sky.vsh:
 * <pre>
 *   Color  = main color rgb + opacity
 *   UV0    = (animation time in seconds, intensity)
 *   UV1    = deep color  (R,G) | (B, flags)       16-bit pairs
 *   UV2    = bright color(R,G) | (B, style)
 *   Normal = shader-specific vector in -1..1 (sky direction, face uv, ribbon coordinates)
 * </pre>
 */
public final class FxVertex {
    public static final int FLAG_THEME_SYNC = 1;
    public static final int FLAG_OUTLINE = 2;

    private FxVertex() {}

    /** Per-draw constants, so the hot path only passes position and the normal vector. */
    public record Params(int mainRgb, float alpha, float time, float intensity, int deepRgb, int brightRgb, int flags, int style) {
        public Params withFlags(int f) { return new Params(mainRgb, alpha, time, intensity, deepRgb, brightRgb, f, style); }
        public Params withStyle(int s) { return new Params(mainRgb, alpha, time, intensity, deepRgb, brightRgb, flags, s); }
    }

    public static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, Params p, float nx, float ny, float nz) {
        int a = Math.max(0, Math.min(255, Math.round(p.alpha() * 255f)));
        int deep = p.deepRgb(), bright = p.brightRgb();
        vc.vertex(m, x, y, z)
            .color((a << 24) | (p.mainRgb() & 0xFFFFFF))
            .texture(p.time(), p.intensity())
            .overlay((((deep >> 16) & 0xFF) << 8) | ((deep >> 8) & 0xFF), ((deep & 0xFF) << 8) | (p.flags() & 0xFF))
            .light((((bright >> 16) & 0xFF) << 8) | ((bright >> 8) & 0xFF), ((bright & 0xFF) << 8) | (p.style() & 0xFF))
            .normal(clamp1(nx), clamp1(ny), clamp1(nz));
    }

    private static float clamp1(float v) { return v < -1f ? -1f : Math.min(v, 1f); }
}
