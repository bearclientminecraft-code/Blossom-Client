package dev.blossom.render.core;

/**
 * Encodes shape parameters into the vanilla entity-style vertex layout
 * (Position, Color, UV0 float2, UV1 short2, UV2 short2, Normal byte3).
 * Every encode has a decode that mirrors the GLSL in shape.vsh / textured.vsh.
 */
public final class VertexCodec {
    private VertexCodec() {}

    public static final float EXTENT_UNITS_PER_PX = 8f;     // UV1 / local-int resolution: 1/8 px
    public static final float TAU = (float) (Math.PI * 2.0);

    public static final int MODE_FILL = 0;
    public static final int MODE_BORDER = 1;
    public static final int MODE_SOFT = 2;
    public static final int MODE_SOFT_CUTOUT = 3;
    public static final int MODE_ARC = 4;

    /** Extent in px -> 1/8 px units, clamped to signed short range. */
    public static int encodeExtent(float px) {
        return Math.max(0, Math.min(32767, Math.round(px * EXTENT_UNITS_PER_PX)));
    }

    public static float decodeExtent(int v) { return v / EXTENT_UNITS_PER_PX; }

    /** Signed extent for per-vertex local coordinates (textured pipeline). */
    public static int encodeSignedExtent(float px) {
        return Math.max(-32768, Math.min(32767, Math.round(px * EXTENT_UNITS_PER_PX)));
    }

    /** radius as fraction of maxRadius, 0..255. */
    public static int encodeRadiusByte(float radius, float maxRadius) {
        if (maxRadius <= 0f) return 0;
        return Math.max(0, Math.min(255, Math.round(radius / maxRadius * 255f)));
    }

    public static float decodeRadiusByte(int b, float maxRadius) { return b / 255f * maxRadius; }

    /** tl | tr<<8 | br<<16 | bl<<24, each as fraction of min(halfW, halfH). */
    public static int packRadii(CornerRadii r, float halfW, float halfH) {
        float maxR = Math.min(halfW, halfH);
        return encodeRadiusByte(r.tl(), maxR)
            | (encodeRadiusByte(r.tr(), maxR) << 8)
            | (encodeRadiusByte(r.br(), maxR) << 16)
            | (encodeRadiusByte(r.bl(), maxR) << 24);
    }

    /** Low 16 bits as the signed short value to put in UV2.x. */
    public static int lo16(int packed) { return (short) (packed & 0xFFFF); }
    /** High 16 bits as the signed short value to put in UV2.y. */
    public static int hi16(int packed) { return (short) ((packed >>> 16) & 0xFFFF); }

    /** Decode as the shader does: index 0=tl,1=tr,2=br,3=bl. */
    public static int unpackRadiusByte(int uv2x, int uv2y, int index) {
        int lo = uv2x & 0xFFFF, hi = uv2y & 0xFFFF;
        return switch (index) {
            case 0 -> lo & 0xFF;
            case 1 -> (lo >> 8) & 0xFF;
            case 2 -> hi & 0xFF;
            default -> (hi >> 8) & 0xFF;
        };
    }

    /** Angle in radians, wrapped to [0, 2pi), to 0..65535. */
    public static int encodeAngle(float rad) {
        float a = rad % TAU;
        if (a < 0f) a += TAU;
        return Math.min(65535, Math.round(a / TAU * 65535f));
    }

    /** Sweep in radians clamped to [0, 2pi] -> 0..65535 (2pi maps to 65535). */
    public static int encodeSweep(float rad) {
        float s = Math.max(0f, Math.min(TAU, rad));
        return Math.round(s / TAU * 65535f);
    }

    public static float decodeAngle(int u16) { return (u16 & 0xFFFF) * (TAU / 65535f); }

    public static int encodeBorderWidth(float px) { return Math.max(0, Math.min(127, Math.round(px * 4f))); }
    public static float decodeBorderWidth(int b) { return b * 0.25f; }

    /**
     * Glass shapes have no softness, so their softness byte carries the FADE (1 - opacity) in 1/127 steps.
     * Byte 0 therefore means fully opaque glass, which is also what every older caller produced.
     */
    public static int encodeGlassFade(float opacity) {
        float o = opacity < 0f ? 0f : Math.min(opacity, 1f);
        return Math.max(0, Math.min(127, Math.round((1f - o) * 127f)));
    }

    /** Mirrors glass.fsh: the shader reads the softness byte as {@code b * 0.5} and divides by 63.5. */
    public static float decodeGlassOpacity(int fadeByte) { return 1f - Math.max(0, Math.min(127, fadeByte)) / 127f; }

    public static int encodeSoftness(float px) { return Math.max(0, Math.min(127, Math.round(px * 2f))); }
    public static float decodeSoftness(int b) { return b * 0.5f; }

    /**
     * Value to pass to VertexConsumer.normal() so the stored byte equals b (0..127).
     * The +0.25 keeps the result correct whether the consumer truncates or rounds.
     */
    public static float normalForByte(int b) {
        int c = Math.max(0, Math.min(127, b));
        return Math.min(1f, (c + 0.25f) / 127f);
    }

    /** Emulates a truncating float->byte conversion of normal(), for tests. */
    public static int byteForNormalTruncating(float n) { return (int) (Math.max(-1f, Math.min(1f, n)) * 127f); }
    /** Emulates a rounding float->byte conversion of normal(), for tests. */
    public static int byteForNormalRounding(float n) { return Math.round(Math.max(-1f, Math.min(1f, n)) * 127f); }

    /** Textured pipeline: uniform corner radius as 0..127 fraction of the smaller half size. */
    public static int encodeRadius127(float radius, float maxRadius) {
        if (maxRadius <= 0f) return 0;
        return Math.max(0, Math.min(127, Math.round(radius / maxRadius * 127f)));
    }
}
