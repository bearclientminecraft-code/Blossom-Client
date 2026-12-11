package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;

/**
 * GCD movement primitive (pre-processor). Port of Nursultan {@code game.runtime.Wp}.
 *
 * <p>Converts a per-axis (velocity-ish request, remaining distance) pair into a GCD-quantized per-tick
 * step with persistent per-axis error and velocity accumulators, an acceleration envelope and an
 * overshoot quantizer. Constants (f_try[5..30]): dead zones 1e-4, vel decay 0.35/0.45, envelope
 * base 1.0/0.62 with multipliers 7.4/1.85/3.25 and adds 0.58/0.24/0.36, overshoot thresholds
 * 0.62/1.08/0.48/0.65, error caps ±1.35/±1.65, min GCD 0.035, gcd≈0 short-circuit 1e-5.
 */
// was: Wp
final class WpPre {

    private static final double MIN_GCD = 0.035;        // was: f_while[0]
    private static final double GCD_EPS = 1e-5;         // was: f_while[1]
    private static final float DEAD = 1e-4f;            // was: f_try[5],[6],[20]

    private final NursRng rng = new NursRng();          // was: (no Wj in Wp — Math.random/Wq static; rng keeps determinism contract)

    private float velYaw;      // was: f_super[0]
    private float velPitch;    // was: f_super[1]
    private float errYaw;      // was: f_super[2]
    private float errPitch;    // was: f_super[3]

    /** was: Wp.m_super() — reset. */
    public void reset() {
        velYaw = 0.0f; velPitch = 0.0f; errYaw = 0.0f; errPitch = 0.0f;   // was: f_try[0..3]
    }

    /**
     * was: Wp.m_super(f, f2, f3, f4, d, bl, bl2, bl3) — main entry.
     * f = yaw request, f2 = pitch request, f3 = yaw remaining, f4 = pitch remaining,
     * d = gcd, bl = force pitch 0, bl2 = wide envelope boost, bl3 = precision mode.
     */
    public PipelineStageRecords.WpResult solve(float f, float f2, float f3, float f4, double d,
                                               boolean zeroPitch, boolean wide, boolean precision) {
        float gcdEff = (float) Math.max(d, MIN_GCD);                       // was: f_double[0]... max(d, 0.035)
        float yaw = stepAccum(f, f3, d, gcdEff, true, wide, precision);    // was: f_long[0]=true
        float pitch = zeroPitch ? 0.0f : stepAccum(f2, f4, d, gcdEff, false, wide, precision);   // was: f_long[1]=false
        return new PipelineStageRecords.WpResult(yaw, pitch);
    }

    /** was: Wp.m_super(f, remaining, d, gcdEff, axisYaw, bl2, bl3) (7-arg) — velocity integration. */
    private float stepAccum(float f, float remaining, double d, float gcdEff, boolean axisYaw,
                            boolean wide, boolean precision) {
        if (Math.abs(f) <= DEAD || Math.abs(remaining) <= DEAD) {          // was: f_try[5],[6]
            setError(axisYaw, getVel(axisYaw) * 0.35f);                    // was: f_try[7]
            setVel(axisYaw, getVel(axisYaw) * 0.45f);                      // was: f_try[8]
            return 0.0f;
        }
        float sign = Math.signum(f);
        float vel = getVel(axisYaw);
        if (Math.signum(vel) != sign) {
            vel = 0.0f;
            setVel(axisYaw, 0.0f);                                         // direction reversal → reset momentum
        }
        float step = sign * Math.min(Math.abs(remaining), Math.abs(f));
        float maxStep = maxEnvelope(d, gcdEff, step, axisYaw, wide, precision);
        float newVel = vel + NursMath.clamp(step - vel, -maxStep, maxStep);
        if (Math.abs(newVel) > Math.abs(f)) newVel = f;                    // clamp momentum to remaining
        float out = overshoot(newVel, f, remaining, d, gcdEff, axisYaw, precision);
        setError(axisYaw, out);
        return out;
    }

    /** was: Wp.maxEnvelope(f, f2, axisYaw, bl2, bl3) (5-arg) — acceleration envelope. */
    private float maxEnvelope(double d, float gcdEff, float f2, boolean axisYaw, boolean wide, boolean precision) {
        float base = axisYaw ? 1.0f : 0.62f;                               // was: f_try[12],[13]
        float mul = wide ? 7.4f : (precision ? 1.85f : 3.25f);             // was: f_try[14],[15],[16]
        float add = wide ? 0.58f : (precision ? 0.24f : 0.36f);            // was: f_try[17],[18],[19]
        return gcdEff * base * mul + Math.abs(f2) * add;
    }

    /** was: Wp.overshoot(f, remaining, d, gcdEff, axisYaw, bl3) (6-arg) — GCD quantize + overshoot bookkeeping. */
    private float overshoot(float f, float request, float remaining, double d, float gcdEff,
                            boolean axisYaw, boolean precision) {
        if (d <= GCD_EPS) return f;                                        // was: f_while[1]
        float aim = f + getErr(axisYaw);
        if (Math.abs(aim) <= DEAD) return 0.0f;                            // was: f_try[20],[21]
        float s = Math.signum(aim);
        int steps = Math.round(Math.abs(aim) / (float) d);
        boolean mustMove = Math.signum(remaining) == s
            && Math.abs(remaining) > gcdEff * (precision ? 0.62f : 1.08f)  // was: f_try[22],[23]
            && Math.abs(request) > gcdEff * 0.48f;                         // was: f_try[24]
        if (steps == 0 && mustMove) steps = 1;
        if (steps == 0) {
            setError(axisYaw, NursMath.clamp(aim, -gcdEff * 1.35f, gcdEff * 1.35f));   // was: f_try[25],[26]
            return 0.0f;                                                   // was: f_try[27]
        }
        float moved = s * steps * (float) d;
        if (Math.signum(remaining) == s && Math.abs(moved) > Math.abs(remaining)
                && Math.abs(remaining) > gcdEff * 0.65f) {                 // was: f_try[28]
            moved = remaining;                                             // don't overshoot past remaining
        }
        setError(axisYaw, NursMath.clamp(aim - moved, -gcdEff * 1.65f, gcdEff * 1.65f));   // was: f_try[29],[30]
        return moved;
    }

    private float getVel(boolean yawAxis) { return yawAxis ? velYaw : velPitch; }
    private void setVel(boolean yawAxis, float v) { if (yawAxis) velYaw = v; else velPitch = v; }
    private float getErr(boolean yawAxis) { return yawAxis ? errYaw : errPitch; }
    private void setError(boolean yawAxis, float v) { if (yawAxis) errYaw = v; else errPitch = v; }
}
