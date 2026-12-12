package dev.blossom.aura.nursultan;

/** sV: snaps an angle to the mouse-sensitivity step relative to the previous angle. */
public final class NGcd {
    private NGcd() {}

    /** sV.m_super(double): ((s * 0.6 + 0.2)^3) * 8 * 0.15. */
    public static double step(double sensitivity) {
        double f = sensitivity * 0.6000000238418579 + 0.20000000298023224;
        return f * f * f * 8.0 * 0.15;
    }

    /** sV.m_super(float prev, float cur, double sens) = cur - ((cur - prev) % step). */
    public static float snap(float prev, float cur, double sensitivity) {
        double s = step(sensitivity);
        return cur - (float) (((double) (cur - prev)) % s);
    }

    /** Applies the snap lazily like cg's getters do; a rotation without the gcd flag is returned unchanged. */
    public static NRot resolve(NRot r, float prevYaw, float prevPitch, double sensitivity) {
        if (!r.gcd()) return r;
        return new NRot(snap(prevYaw, r.yaw(), sensitivity), snap(prevPitch, r.pitch(), sensitivity), true, r.flag4());
    }
}
