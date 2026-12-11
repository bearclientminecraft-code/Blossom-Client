package dev.blossom.aura.nursultan.core;

/** Math helpers. Port of the used subset of Nursultan {@code game.runtime.OOCJ} (MathHelper mirror) and {@code sV}. */
public final class NursMath {
    private NursMath() {}

    /** was: OOCJ.m_double(float) */
    public static float wrapDegrees(float v) {
        float f = v % 360.0f;
        if (f >= 180.0f) f -= 360.0f;
        if (f < -180.0f) f += 360.0f;
        return f;
    }

    /** was: OOCJ.m_super(float,float,float) */
    public static float clamp(float v, float lo, float hi) {
        if (v < lo) return lo;
        return Math.min(v, hi);
    }

    public static double clamp(double v, double lo, double hi) {
        if (v < lo) return lo;
        return Math.min(v, hi);
    }

    /** was: OOCJ.m_const(float,float,float) — t-lerp from {@code from} to {@code to}. */
    public static float lerp(float t, float from, float to) { return from + t * (to - from); }

    public static double lerp(double t, double from, double to) { return from + t * (to - from); }

    /** was: OOCJ.m_try(double,double) → atan2 in degrees (converted by callers). */
    public static double atan2Deg(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }

    /** was: sx.m_while(double) / OOCJ degree conversion. */
    public static float toDegrees(double rad) { return (float) Math.toDegrees(rad); }

    /** was: OOCJ.m_super(double) — sqrt (original used an approximation; exact is behaviorally equal here). */
    public static double sqrt(double d) { return Math.sqrt(d); }

    /** GCD step in degrees for a mouse sensitivity in [0..1]. was: sV.m_super(double) */
    public static double gcdStep(double sensitivity) {
        double d = sensitivity * 0.6 + 0.2;
        return d * d * d * 8.0 * 0.15;
    }

    /**
     * Snaps {@code value} onto the mouse-sensitivity grid using {@code refYaw} as a grid-aligned reference.
     * was: sV.m_super(float,float,double): {@code value -= (value - ref) % step}.
     */
    public static float gcdQuantize(float refYaw, float value, double sensitivity) {
        double step = gcdStep(sensitivity);
        if (step <= 0.0) return value;
        return value - (float) ((value - refYaw) % step);
    }
}
