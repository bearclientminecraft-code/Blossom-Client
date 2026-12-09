package dev.blossom.aura.rotation;

/** Pure rotation math. No game access. Angles in degrees, Y is up. */
public final class RotationMath {
    private RotationMath() {
    }

    /** Input as the vanilla client uses it: forward +1 = W, strafe +1 = left (A). */
    public record MoveInput(int forward, int strafe) {
    }

    public static float wrap(float a) {
        if (!Float.isFinite(a)) {
            return 0f;
        }
        a %= 360f;
        if (a >= 180f) {
            a -= 360f;
        } else if (a < -180f) {
            a += 360f;
        }
        return a;
    }

    public static float clampPitch(float p) {
        return Math.max(-90f, Math.min(90f, p));
    }

    public static Rotation toTarget(double ex, double ey, double ez, double tx, double ty, double tz) {
        double dx = tx - ex;
        double dy = ty - ey;
        double dz = tz - ez;
        double h = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, h));
        return new Rotation(wrap(yaw), clampPitch(pitch));
    }

    /**
     * Smallest rotation step the vanilla mouse can produce for a given sensitivity option (0..1).
     * Formula: f = s*0.6+0.2; step = f^3 * 8 * 0.15. Verify it against your mappings (Mouse handler / Entity.turn).
     */
    public static double gcdStep(double sensitivity) {
        double f = sensitivity * 0.6 + 0.2;
        return f * f * f * 8.0 * 0.15;
    }

    /** Snaps the change from base to desired onto the sensitivity grid. Yaw stays continuous (not wrapped). */
    public static Rotation quantize(Rotation base, Rotation desired, double step) {
        if (!(step > 1e-6) || !Double.isFinite(step)) {
            return desired;
        }
        float dy = wrap(desired.yaw() - base.yaw());
        float dp = desired.pitch() - base.pitch();
        float y = base.yaw() + (float) (Math.round(dy / step) * step);
        float p = clampPitch(base.pitch() + (float) (Math.round(dp / step) * step));
        return new Rotation(y, p);
    }

    /** Real angle between two look directions, degrees 0..180. */
    public static double angleBetween(Rotation a, Rotation b) {
        double[] va = dir(a);
        double[] vb = dir(b);
        double dot = va[0] * vb[0] + va[1] * vb[1] + va[2] * vb[2];
        dot = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(dot));
    }

    private static double[] dir(Rotation r) {
        double y = Math.toRadians(r.yaw());
        double p = Math.toRadians(r.pitch());
        double cp = Math.cos(p);
        return new double[]{-cp * Math.sin(y), -Math.sin(p), cp * Math.cos(y)};
    }

    /**
     * Rotation correction: remaps WASD so the player still moves relative to realYaw
     * while sentYaw is what the server sees. Result is snapped to the 8 vanilla directions.
     */
    public static MoveInput correctMovement(MoveInput in, float realYaw, float sentYaw) {
        if (in.forward() == 0 && in.strafe() == 0) {
            return in;
        }
        double d = Math.toRadians(realYaw - sentYaw);
        double c = Math.cos(d);
        double s = Math.sin(d);
        double ns = in.strafe() * c - in.forward() * s;
        double nf = in.strafe() * s + in.forward() * c;
        int k = (int) Math.round(Math.atan2(nf, ns) / (Math.PI / 4.0));
        int outStrafe = (int) Math.round(Math.cos(k * Math.PI / 4.0));
        int outForward = (int) Math.round(Math.sin(k * Math.PI / 4.0));
        return new MoveInput(outForward, outStrafe);
    }

    static double remaining(Rotation a, Rotation b) {
        return Math.hypot(wrap(b.yaw() - a.yaw()), b.pitch() - a.pitch());
    }
}
