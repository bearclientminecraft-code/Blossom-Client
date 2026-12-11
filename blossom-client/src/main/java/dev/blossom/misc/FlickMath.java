package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;

/**
 * Pure math for the PearlCatch camera flick (no Minecraft). The camera is moved along the great circle between two look
 * directions instead of blending yaw and pitch separately: a yaw/pitch blend spins the view when the aim point is almost
 * straight up or down (yaw is nearly undefined there and flips by up to 180 degrees between frames).
 */
public final class FlickMath {
    /** Slack on the per-frame turn limit, so a small jump of the moving target is not clipped but a large one is. */
    public static final double CAP_SLACK = 1.25;
    /**
     * While aiming, the camera may stay up to this many degrees (of view direction) short of the exact aim in yaw. Near
     * straight up or down a big yaw change moves the view only a little, so this stops the yaw from swinging there; it
     * stays below the 0.75 degree fire tolerance.
     */
    public static final double POLE_HOLD_DEG = 0.4;

    private FlickMath() {}

    /** Smoothstep: zero speed at both ends, peak speed 1.5 times the average. */
    public static double smooth(double p) {
        double c = Math.max(0.0, Math.min(1.0, p));
        return c * c * (3.0 - 2.0 * c);
    }

    /**
     * Flick duration for a turn of {@code angleDeg}: long enough that the peak turn speed stays at or below
     * {@code peakDegPerSec}, never shorter than {@code minMs}.
     */
    public static long durationMs(double angleDeg, long minMs, double peakDegPerSec) {
        long floor = Math.max(0L, minMs);
        if (!(angleDeg > 0.0) || !(peakDegPerSec > 0.0) || !Double.isFinite(angleDeg) || !Double.isFinite(peakDegPerSec)) return floor;
        return Math.max(floor, (long) Math.ceil(angleDeg * 1.5 / peakDegPerSec * 1000.0));
    }

    /** Largest turn per rendered frame, degrees. */
    public static double maxStepDeg(double peakDegPerSec, long frameMs) {
        return Math.max(0.0, peakDegPerSec) * (Math.max(1L, frameMs) / 1000.0) * CAP_SLACK;
    }

    /**
     * Number of client ticks from the last processed tick until the tick that fires: the first tick that happens at or
     * after {@code flickEndMs}, at least 1. It only changes when a tick runs, so the aim point does not jump between ticks.
     */
    public static int fireTicks(long flickEndMs, long lastTickMs) {
        return (int) Math.max(1L, (long) Math.ceil((flickEndMs - lastTickMs) / PearlPhysics.TICK_MS));
    }

    /** Unit look vector, Minecraft convention (yaw 0 looks along +Z, pitch -90 looks up). */
    static double[] dir(Rotation r) {
        double y = Math.toRadians(r.yaw()), p = Math.toRadians(r.pitch());
        return new double[]{-Math.cos(p) * Math.sin(y), -Math.sin(p), Math.cos(p) * Math.cos(y)};
    }

    /** Point at fraction {@code t} of the great-circle arc from {@code a} to {@code b}. */
    public static Rotation slerp(Rotation a, Rotation b, double t) {
        double[] va = dir(a), vb = dir(b);
        double dot = Math.max(-1.0, Math.min(1.0, va[0] * vb[0] + va[1] * vb[1] + va[2] * vb[2]));
        double theta = Math.acos(dot);
        if (theta < 1e-6 || Math.PI - theta < 1e-4) {   // same direction, or exactly opposite: the arc is undefined
            float yaw = a.yaw() + (float) (RotationMath.wrap(b.yaw() - a.yaw()) * t);
            return new Rotation(yaw, RotationMath.clampPitch(a.pitch() + (float) ((b.pitch() - a.pitch()) * t)));
        }
        double s = Math.sin(theta), wa = Math.sin((1.0 - t) * theta) / s, wb = Math.sin(t * theta) / s;
        return RotationMath.toTarget(0, 0, 0, wa * va[0] + wb * vb[0], wa * va[1] + wb * vb[1], wa * va[2] + wb * vb[2]);
    }

    /**
     * One frame of the camera path.
     *
     * @param from          rotation at the start of the flick
     * @param to            current aim rotation (moves while the pearl flies)
     * @param last          rotation set on the previous frame (continuous yaw)
     * @param eased         eased progress 0..1 along from -> to
     * @param maxStepDeg    largest turn allowed this frame (yaw and pitch change together)
     * @param poleHoldDeg   yaw error (as view-direction degrees) that may be left uncorrected while eased < 1, 0 = aim exactly
     * @return the rotation to set; its yaw is continuous with {@code last}, so it never takes the long way round
     */
    public static Rotation step(Rotation from, Rotation to, Rotation last, double eased, double maxStepDeg, double poleHoldDeg) {
        Rotation d = eased >= 1.0 ? to : slerp(from, to, eased);
        float pitch = RotationMath.clampPitch(d.pitch());
        float dyaw = RotationMath.wrap(d.yaw() - last.yaw());
        if (poleHoldDeg > 0.0 && eased < 1.0) {   // the last frames always aim exactly, so the camera can reach the fire tolerance
            double slack = poleHoldDeg / Math.max(Math.cos(Math.toRadians(pitch)), 1e-6);   // yaw degrees worth poleHoldDeg of view
            dyaw = Math.abs(dyaw) <= slack ? 0f : (float) (dyaw - Math.copySign(slack, dyaw));
        }
        float dpitch = pitch - last.pitch();
        double len = Math.hypot(dyaw, dpitch);
        double k = len > maxStepDeg && len > 0.0 ? maxStepDeg / len : 1.0;
        return new Rotation(last.yaw() + (float) (dyaw * k), RotationMath.clampPitch(last.pitch() + (float) (dpitch * k)));
    }

    /** Same view within {@code 0.01} degrees in yaw (modulo 360) and pitch. */
    public static boolean sameView(Rotation a, Rotation b) {
        return Math.abs(RotationMath.wrap(a.yaw() - b.yaw())) < 0.01f && Math.abs(a.pitch() - b.pitch()) < 0.01f;
    }
}
