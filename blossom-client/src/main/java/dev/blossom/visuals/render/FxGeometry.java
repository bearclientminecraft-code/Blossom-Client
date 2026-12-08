package dev.blossom.visuals.render;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Geometry for the Visuals FX pipelines, written with {@link FxVertex}. All coordinates are camera-relative.
 */
public final class FxGeometry {
    private FxGeometry() {}

    private static final float INV_SQRT3 = 0.57735026f;

    /** Corner signs of the 6 cube faces, 4 corners each. */
    private static final int[][] FACES = {
        {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1},   // -X
        {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1},       // +X
        {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1},   // -Y
        {-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1},       // +Y
        {-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1},   // -Z
        {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1},       // +Z
    };

    /**
     * Sky cube of half size {@code r} around the camera. The normal of every corner is its direction, so the
     * interpolated normal is the exact view direction (all corners have the same length).
     */
    public static void skyCube(VertexConsumer vc, Matrix4f m, float r, FxVertex.Params p) {
        for (int[] f : FACES) {
            for (int v = 0; v < 4; v++) {
                int sx = f[v * 3], sy = f[v * 3 + 1], sz = f[v * 3 + 2];
                FxVertex.put(vc, m, sx * r, sy * r, sz * r, p, sx * INV_SQRT3, sy * INV_SQRT3, sz * INV_SQRT3);
            }
        }
    }

    /** The 6 faces of a box, each with face coordinates (u, v) in 0..1 in the normal. */
    public static void boxFaces(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                                FxVertex.Params p) {
        // bottom / top
        face(vc, m, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(vc, m, p, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        // north / south
        face(vc, m, p, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        face(vc, m, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        // west / east
        face(vc, m, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(vc, m, p, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void face(VertexConsumer vc, Matrix4f m, FxVertex.Params p,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        FxVertex.put(vc, m, ax, ay, az, p, 0f, 0f, 0f);
        FxVertex.put(vc, m, bx, by, bz, p, 1f, 0f, 0f);
        FxVertex.put(vc, m, cx, cy, cz, p, 1f, 1f, 0f);
        FxVertex.put(vc, m, dx, dy, dz, p, 0f, 1f, 0f);
    }

    /**
     * The 12 edges of a box as camera-facing glow ribbons. Normal = (position along the whole outline 0..1,
     * across the ribbon -1..1, 0); the fragment shader draws a bright core and a soft glow from it.
     *
     * @param halfWidth half ribbon width in blocks at a distance of 1 block; it grows with distance so the outline
     *                  keeps a similar size on screen
     */
    public static void boxOutline(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                                  float halfWidth, FxVertex.Params p) {
        float[][] e = {
            {x0, y0, z0, x1, y0, z0}, {x1, y0, z0, x1, y0, z1}, {x1, y0, z1, x0, y0, z1}, {x0, y0, z1, x0, y0, z0},
            {x0, y1, z0, x1, y1, z0}, {x1, y1, z0, x1, y1, z1}, {x1, y1, z1, x0, y1, z1}, {x0, y1, z1, x0, y1, z0},
            {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x1, y0, z1, x1, y1, z1}, {x0, y0, z1, x0, y1, z1}};
        float total = 0f;
        float[] len = new float[e.length];
        for (int i = 0; i < e.length; i++) {
            float[] l = e[i];
            len[i] = (float) Math.sqrt(sq(l[3] - l[0]) + sq(l[4] - l[1]) + sq(l[5] - l[2]));
            total += len[i];
        }
        if (total <= 1e-6f) return;
        float s = 0f;
        for (int i = 0; i < e.length; i++) {
            float[] l = e[i];
            float s0 = s / total, s1 = (s + len[i]) / total;
            s += len[i];
            ribbon(vc, m, l[0], l[1], l[2], l[3], l[4], l[5], halfWidth, s0, s1, p);
        }
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                               float halfWidth, float s0, float s1, FxVertex.Params p) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dl < 1e-6f) return;
        float mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f, mz = (az + bz) * 0.5f;
        float dist = Math.max(1f, (float) Math.sqrt(mx * mx + my * my + mz * mz));
        float hw = halfWidth * (0.6f + 0.4f * dist);   // keep a similar on-screen width
        // side = dir x toCamera(mid): the ribbon faces the camera at the origin
        float sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
        float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1e-6f) return;
        float k = hw / sl;
        sx *= k; sy *= k; sz *= k;
        // extend both ends by half a width so the corners close without gaps
        float ex = dx / dl * hw * 0.5f, ey = dy / dl * hw * 0.5f, ez = dz / dl * hw * 0.5f;
        ax -= ex; ay -= ey; az -= ez;
        bx += ex; by += ey; bz += ez;
        FxVertex.put(vc, m, ax - sx, ay - sy, az - sz, p, s0, -1f, 0f);
        FxVertex.put(vc, m, ax + sx, ay + sy, az + sz, p, s0, 1f, 0f);
        FxVertex.put(vc, m, bx + sx, by + sy, bz + sz, p, s1, 1f, 0f);
        FxVertex.put(vc, m, bx - sx, by - sy, bz - sz, p, s1, -1f, 0f);
    }

    private static float sq(float v) { return v * v; }
}
