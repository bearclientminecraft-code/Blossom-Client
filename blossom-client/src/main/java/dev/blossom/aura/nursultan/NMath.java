package dev.blossom.aura.nursultan;

import java.util.function.DoubleBinaryOperator;

/** Port of the OOCJ / sx helpers used by the rotation modes (OOCJ is a copy of vanilla MathHelper). */
public final class NMath {
    private NMath() {}

    /** Vanilla MathHelper.atan2 is table based; the game glue replaces this with {@code MathHelper::atan2}. */
    public static volatile DoubleBinaryOperator atan2 = Math::atan2;

    private static final float[] SIN = new float[65536];
    static {
        for (int i = 0; i < SIN.length; i++) SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
    }

    /** OOCJ.m_super(float): table sine, radians in. */
    public static float sin(float x) { return SIN[(int) (x * 10430.378f) & 65535]; }
    /** OOCJ.m_while(float): table cosine, radians in. */
    public static float cos(float x) { return SIN[(int) (x * 10430.378f + 16384.0f) & 65535]; }

    /** OOCJ.m_double(float). */
    public static float wrapDegrees(float v) {
        float r = v % 360.0f;
        if (r >= 180.0f) r -= 360.0f;
        if (r < -180.0f) r += 360.0f;
        return r;
    }
    /** OOCJ.m_super(float,float,float): clamp (min wins when v < min, otherwise min(v, max)). */
    public static float clamp(float v, float min, float max) { return v < min ? min : Math.min(v, max); }
    /** OOCJ.m_super(double,double,double). */
    public static double clampD(double v, double min, double max) { return v < min ? min : Math.min(v, max); }
    /** OOCJ.m_const(t, a, b). */
    public static float lerp(float t, float a, float b) { return a + t * (b - a); }

    /** pG.m_super(float,float,float): moves {@code cur} toward {@code target} by at most {@code max}. */
    public static float stepToward(float cur, float target, float max) {
        float d = cur - target;
        float step = Math.min(Math.abs(d), max);
        return cur + (d < 0.0f ? step : -step);
    }

    /** pK.m_super(double x4): lerp toward {@code to} by k, but only when the distance is at least {@code threshold}. */
    public static double reduce(double k, double from, double to, double threshold) {
        double r = from + k * (to - from);
        if (Math.abs(to - from) < threshold) r = from;
        return r;
    }

    /** Float constants as the game stores them (OOCJ.f_transient / f_long), widened to double like the bytecode does. */
    public static final double RAD_TO_DEG = 57.29578f;
    public static final double DEG_TO_RAD = 0.017453292f;
}
