package dev.blossom.render.core;

/** Gradient helpers that produce per-corner vertex colors (the GPU interpolates between them). */
public final class Gradient {
    private Gradient() {}

    /**
     * Linear gradient c0 -> c1 along angleDeg (0 = left to right, 90 = top to bottom) across a
     * shape of half size (halfW, halfH). Colors are evaluated at the corners of a quad expanded by
     * (expand) pixels on every side, with extrapolation, so the gradient stays exact inside the shape.
     * out order: TL, TR, BR, BL.
     */
    public static void linearCorners(int c0, int c1, float angleDeg, float halfW, float halfH, float expand, int[] out) {
        double rad = Math.toRadians(angleDeg);
        float dx = (float) Math.cos(rad), dy = (float) Math.sin(rad);
        float extent = Math.abs(dx) * halfW + Math.abs(dy) * halfH;
        if (extent < 1e-4f) extent = 1f;
        float ex = halfW + expand, ey = halfH + expand;
        out[0] = at(c0, c1, -ex, -ey, dx, dy, extent);
        out[1] = at(c0, c1, ex, -ey, dx, dy, extent);
        out[2] = at(c0, c1, ex, ey, dx, dy, extent);
        out[3] = at(c0, c1, -ex, ey, dx, dy, extent);
    }

    private static int at(int c0, int c1, float px, float py, float dx, float dy, float extent) {
        float t = 0.5f + (px * dx + py * dy) / (2f * extent);
        return Color.lerpExtrapolated(c0, c1, t);
    }

    public static void solidCorners(int c, int[] out) { out[0] = c; out[1] = c; out[2] = c; out[3] = c; }
}
