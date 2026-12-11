package dev.blossom.render.mc.esp.nursultan;

import dev.blossom.render.mc.WorldRenderer;
import net.minecraft.util.math.Vec3d;

/**
 * Shared billboard helper for the Nursultan ESP renderers. The sprites go through the textured world path
 * ({@link WorldRenderer#texturedQuad}): target.png for the Square sprite, glow.png for Spirits and halos.
 * This replaces the previous procedural quads-only substitution (see NURSULTAN_AURA.md, item 3).
 */
final class NursEspQuads {
    private NursEspQuads() {}

    /**
     * Textured billboard with an arbitrary right/up basis and four corner colors (ARGB).
     * UV (0,0) is the top-left corner of the image; culling is off.
     */
    static void billboard(WorldRenderer world, net.minecraft.util.Identifier texture, double x, double y, double z,
                          Vec3d right, Vec3d up, double half,
                          int cTopLeft, int cTopRight, int cBottomRight, int cBottomLeft) {
        double rx = right.x, ry = right.y, rz = right.z;
        double ux = up.x, uy = up.y, uz = up.z;
        double[] v = new double[12];
        v[0] = x - rx * half + ux * half; v[1] = y - ry * half + uy * half; v[2] = z - rz * half + uz * half;
        v[3] = x + rx * half + ux * half; v[4] = y + ry * half + uy * half; v[5] = z + rz * half + uz * half;
        v[6] = x + rx * half - ux * half; v[7] = y + ry * half - uy * half; v[8] = z + rz * half - uz * half;
        v[9] = x - rx * half - ux * half; v[10] = y - ry * half - uy * half; v[11] = z - rz * half - uz * half;
        world.texturedQuad(texture, v, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f,
            cTopLeft, cTopRight, cBottomRight, cBottomLeft, true);
    }
}
