package dev.blossom.render.mc;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * World-space primitives: lines, filled quads/boxes, box outlines, with per-vertex colors and alpha,
 * depth-tested or through-walls, plus textured quads (Target ESP sprites/glow). Primitives are collected during
 * the frame (in absolute world coordinates, doubles) and emitted camera-relative in {@link #flush}, so nothing
 * is lost to float precision far from the origin. Lines are camera-facing ribbons with a width in world units,
 * so no line-width state is needed. Buffers are reused between frames.
 */
public final class WorldRenderer {
    private static final int DEPTH = 0, NO_DEPTH = 1;

    private final double[][] quadPos = {new double[12 * 64], new double[12 * 64]};
    private final int[][] quadCol = {new int[4 * 64], new int[4 * 64]};
    private final int[] quadCount = new int[2];

    private final double[][] linePos = {new double[6 * 64], new double[6 * 64]};
    private final float[][] lineWidth = {new float[64], new float[64]};
    private final int[][] lineCol = {new int[2 * 64], new int[2 * 64]};
    private final int[] lineCount = new int[2];

    public boolean hasPending() {
        return quadCount[0] + quadCount[1] + lineCount[0] + lineCount[1] > 0 || !texBatches.isEmpty();
    }

    // ---- lines ----
    public void line(Vec3d a, Vec3d b, int color, float width, boolean throughWalls) {
        line(a.x, a.y, a.z, b.x, b.y, b.z, color, color, width, throughWalls);
    }

    public void line(double x1, double y1, double z1, double x2, double y2, double z2,
                     int colorA, int colorB, float width, boolean throughWalls) {
        if (!finite(x1, y1, z1) || !finite(x2, y2, z2) || !(width > 0f)) return;
        int c = throughWalls ? NO_DEPTH : DEPTH;
        int n = lineCount[c];
        if (n == lineWidth[c].length) {
            linePos[c] = Arrays.copyOf(linePos[c], linePos[c].length * 2);
            lineWidth[c] = Arrays.copyOf(lineWidth[c], lineWidth[c].length * 2);
            lineCol[c] = Arrays.copyOf(lineCol[c], lineCol[c].length * 2);
        }
        double[] p = linePos[c];
        int o = n * 6;
        p[o] = x1; p[o + 1] = y1; p[o + 2] = z1; p[o + 3] = x2; p[o + 4] = y2; p[o + 5] = z2;
        lineWidth[c][n] = width;
        lineCol[c][2 * n] = colorA;
        lineCol[c][2 * n + 1] = colorB;
        lineCount[c] = n + 1;
    }

    // ---- quads ----
    /** Quad with vertices in order v0..v3 (any winding; culling is off). */
    public void quad(double[] v12, int c0, int c1, int c2, int c3, boolean throughWalls) {
        for (double d : v12) if (!Double.isFinite(d)) return;
        int c = throughWalls ? NO_DEPTH : DEPTH;
        int n = quadCount[c];
        if (n * 4 == quadCol[c].length) {
            quadPos[c] = Arrays.copyOf(quadPos[c], quadPos[c].length * 2);
            quadCol[c] = Arrays.copyOf(quadCol[c], quadCol[c].length * 2);
        }
        System.arraycopy(v12, 0, quadPos[c], n * 12, 12);
        int o = n * 4;
        quadCol[c][o] = c0; quadCol[c][o + 1] = c1; quadCol[c][o + 2] = c2; quadCol[c][o + 3] = c3;
        quadCount[c] = n + 1;
    }

    // ---- boxes ----
    public void fillBox(Box b, int bottomColor, int topColor, boolean throughWalls) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        // bottom, top
        quad(new double[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, bottomColor, bottomColor, bottomColor, bottomColor, throughWalls);
        quad(new double[]{x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, topColor, topColor, topColor, topColor, throughWalls);
        // sides: bottom edge then top edge
        quad(new double[]{x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0}, bottomColor, bottomColor, topColor, topColor, throughWalls);
        quad(new double[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, bottomColor, bottomColor, topColor, topColor, throughWalls);
        quad(new double[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, bottomColor, bottomColor, topColor, topColor, throughWalls);
        quad(new double[]{x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0}, bottomColor, bottomColor, topColor, topColor, throughWalls);
    }

    public void fillBox(Box b, int color, boolean throughWalls) { fillBox(b, color, color, throughWalls); }

    public void outlineBox(Box b, int color, float width, boolean throughWalls) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        double[][] e = {
            {x0, y0, z0, x1, y0, z0}, {x1, y0, z0, x1, y0, z1}, {x1, y0, z1, x0, y0, z1}, {x0, y0, z1, x0, y0, z0},
            {x0, y1, z0, x1, y1, z0}, {x1, y1, z0, x1, y1, z1}, {x1, y1, z1, x0, y1, z1}, {x0, y1, z1, x0, y1, z0},
            {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x1, y0, z1, x1, y1, z1}, {x0, y0, z1, x0, y1, z1}};
        for (double[] l : e) line(l[0], l[1], l[2], l[3], l[4], l[5], color, color, width, throughWalls);
    }

    public void box(Box b, int fill, int outline, float lineWidth, boolean throughWalls) {
        fillBox(b, fill, throughWalls);
        outlineBox(b, outline, lineWidth, throughWalls);
    }

    // ---- textured quads ----

    /** One texture's growable quad buffers (one per depth mode). */
    private static final class TexBatch {
        double[] pos = new double[12 * 16];   // 4 vertices × xyz per quad
        float[] uv = new float[8 * 16];       // 4 vertices × (u, v) per quad
        int[] col = new int[4 * 16];          // 4 vertex colors per quad
        int count;

        void add(double[] v12, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3,
                 int c0, int c1, int c2, int c3) {
            if (count * 12 == pos.length) {
                pos = Arrays.copyOf(pos, pos.length * 2);
                uv = Arrays.copyOf(uv, uv.length * 2);
                col = Arrays.copyOf(col, col.length * 2);
            }
            System.arraycopy(v12, 0, pos, count * 12, 12);
            int uo = count * 8, co = count * 4;
            uv[uo] = u0; uv[uo + 1] = v0; uv[uo + 2] = u1; uv[uo + 3] = v1;
            uv[uo + 4] = u2; uv[uo + 5] = v2; uv[uo + 6] = u3; uv[uo + 7] = v3;
            col[co] = c0; col[co + 1] = c1; col[co + 2] = c2; col[co + 3] = c3;
            count++;
        }

        void clear() { count = 0; }
    }

    private final Map<Identifier, TexBatch[]> texBatches = new LinkedHashMap<>();
    private static final double[] TEX_V = new double[12];

    /**
     * Textured quad with per-vertex colors (POSITION_TEXTURE_COLOR). Vertex order v0..v3 matches (u,v) pairs;
     * culling is off, so any winding works. Draws on the Target ESP textures only touch a handful of quads, so
     * the per-frame allocation is just the shared scratch array.
     */
    public void texturedQuad(Identifier texture, double[] v12, float u0, float v0, float u1, float v1,
                             float u2, float v2, float u3, float v3,
                             int c0, int c1, int c2, int c3, boolean throughWalls) {
        if (texture == null) return;
        for (double d : v12) if (!Double.isFinite(d)) return;
        TexBatch[] pair = texBatches.computeIfAbsent(texture, k -> new TexBatch[]{new TexBatch(), new TexBatch()});
        pair[throughWalls ? NO_DEPTH : DEPTH].add(v12, u0, v0, u1, v1, u2, v2, u3, v3, c0, c1, c2, c3);
    }

    /** Camera-facing billboard with an arbitrary right/up basis, uniform color, full 0..1 UV. */
    public void texturedBillboard(Identifier texture, double x, double y, double z,
                                  double rx, double ry, double rz, double ux, double uy, double uz,
                                  double half, int argb, boolean throughWalls) {
        TEX_V[0] = x - rx * half + ux * half; TEX_V[1] = y - ry * half + uy * half; TEX_V[2] = z - rz * half + uz * half;
        TEX_V[3] = x + rx * half + ux * half; TEX_V[4] = y + ry * half + uy * half; TEX_V[5] = z + rz * half + uz * half;
        TEX_V[6] = x + rx * half - ux * half; TEX_V[7] = y + ry * half - uy * half; TEX_V[8] = z + rz * half - uz * half;
        TEX_V[9] = x - rx * half - ux * half; TEX_V[10] = y - ry * half - uy * half; TEX_V[11] = z - rz * half - uz * half;
        texturedQuad(texture, TEX_V, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, argb, argb, argb, argb, throughWalls);
    }

    // ---- emit ----
    /**
     * Emits and clears everything collected so far. {@code matrices} must be the stack whose top
     * transforms camera-relative coordinates to clip space for the current stage (view rotation included);
     * {@code consumers} the provider vanilla flushes after this stage.
     */
    public void flush(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        if (!hasPending()) return;
        Matrix4f m = matrices.peek().getPositionMatrix();
        for (int c = 0; c < 2; c++) {
            if (quadCount[c] + lineCount[c] == 0) continue;
            VertexConsumer vc = consumers.getBuffer(c == DEPTH ? WorldLayers.QUADS_DEPTH : WorldLayers.QUADS_NO_DEPTH);
            emitQuads(vc, m, camera, c);
            emitLines(vc, m, camera, c);
            quadCount[c] = 0;
            lineCount[c] = 0;
        }
        for (Map.Entry<Identifier, TexBatch[]> e : texBatches.entrySet()) {
            TexBatch[] pair = e.getValue();
            for (int c = 0; c < 2; c++) {
                if (pair[c].count == 0) continue;
                VertexConsumer vc = consumers.getBuffer(WorldLayers.textured(e.getKey(), c == DEPTH));
                emitTexQuads(vc, m, camera, pair[c]);
                pair[c].clear();
            }
        }
        texBatches.clear();
    }

    /** Drops pending primitives (e.g. when the world hook is unavailable) so buffers cannot grow unbounded. */
    public void discard() {
        quadCount[0] = quadCount[1] = lineCount[0] = lineCount[1] = 0;
        for (TexBatch[] pair : texBatches.values()) {
            pair[0].clear();
            pair[1].clear();
        }
        texBatches.clear();
    }

    private void emitTexQuads(VertexConsumer vc, Matrix4f m, Vec3d cam, TexBatch b) {
        for (int q = 0; q < b.count; q++) {
            for (int v = 0; v < 4; v++) {
                int po = q * 12 + v * 3, uo = q * 8 + v * 2;
                vc.vertex(m, (float) (b.pos[po] - cam.x), (float) (b.pos[po + 1] - cam.y), (float) (b.pos[po + 2] - cam.z))
                    .texture(b.uv[uo], b.uv[uo + 1])
                    .color(b.col[q * 4 + v]);
            }
        }
    }

    private void emitQuads(VertexConsumer vc, Matrix4f m, Vec3d cam, int c) {
        double[] p = quadPos[c];
        int[] col = quadCol[c];
        for (int q = 0; q < quadCount[c]; q++) {
            for (int v = 0; v < 4; v++) {
                int o = q * 12 + v * 3;
                vc.vertex(m, (float) (p[o] - cam.x), (float) (p[o + 1] - cam.y), (float) (p[o + 2] - cam.z)).color(col[q * 4 + v]);
            }
        }
    }

    private void emitLines(VertexConsumer vc, Matrix4f m, Vec3d cam, int c) {
        double[] p = linePos[c];
        for (int i = 0; i < lineCount[c]; i++) {
            int o = i * 6;
            float ax = (float) (p[o] - cam.x), ay = (float) (p[o + 1] - cam.y), az = (float) (p[o + 2] - cam.z);
            float bx = (float) (p[o + 3] - cam.x), by = (float) (p[o + 4] - cam.y), bz = (float) (p[o + 5] - cam.z);
            float dx = bx - ax, dy = by - ay, dz = bz - az;
            float mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f, mz = (az + bz) * 0.5f;
            // side = dir x toEye(mid), the ribbon faces the camera at the origin
            float sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
            float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (len < 1e-6f) { // line points at the camera: use any perpendicular
                sx = dy; sy = -dx; sz = 0f;
                len = (float) Math.sqrt(sx * sx + sy * sy);
                if (len < 1e-6f) continue;
            }
            float k = lineWidth[c][i] * 0.5f / len;
            sx *= k; sy *= k; sz *= k;
            int ca = lineCol[c][2 * i], cb = lineCol[c][2 * i + 1];
            vc.vertex(m, ax - sx, ay - sy, az - sz).color(ca);
            vc.vertex(m, ax + sx, ay + sy, az + sz).color(ca);
            vc.vertex(m, bx + sx, by + sy, bz + sz).color(cb);
            vc.vertex(m, bx - sx, by - sy, bz - sz).color(cb);
        }
    }

    private static boolean finite(double a, double b, double c) {
        return Double.isFinite(a) && Double.isFinite(b) && Double.isFinite(c);
    }
}
