package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Micro-correction / jitter finisher. Port of Nursultan {@code game.runtime.Wg}.
 *
 * <p>Applies small randomized corrective nudges (signed jitter ±f·clamp(triangular(0.19,0.83)+dither,
 * 0.08, 0.92)) on top of a target rotation (with an optional pitch-locked mode), verifies validity
 * with a 5-candidate scan (mults {0.72, 0.48, 0.26, −0.38, −0.18}), and bumps the returned speed
 * floors slightly. Retrigger 34/48..96/145 ms. Output was: Wa(rotation, yawSpeed, pitchSpeed).
 */
// was: Wg
final class WgMicro {

    private static final double GCD_EPS = 1e-5;    // was: f_try[0]
    private static final double MIN_GCD = 0.035;   // was: f_try[1]
    private static final float DEAD = 1e-4f;

    private final NursRng rng = new NursRng();     // was: f_super[0] = Wj

    private long nextRetime;       // was: f_super[1]
    private float jitterYaw;       // was: f_super[2]
    private float jitterPitch;     // was: f_super[3]
    private float yawSpeedBump;    // was: f_super[4]
    private float pitchSpeedBump;  // was: f_super[5]

    /** was: Wg.m_super() — reset. */
    public void reset() {
        nextRetime = 0L;
        jitterYaw = 0.0f;
        jitterPitch = 0.0f;
        yawSpeedBump = 0.0f;
        pitchSpeedBump = 0.0f;
        rng.reset();
    }

    /**
     * was: Wg.m_super(pa, ORn, cg from, cg to, double gcd, boolean lockPitch, boolean b8, boolean b9,
     * boolean b10, boolean b11, float yawSpeedIn, float pitchSpeedIn) (line 186).
     */
    public PipelineStageRecords.WaOut solve(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                                            double gcd, boolean lockPitch, boolean b8, boolean b9,
                                            boolean b10, boolean b11, float yawSpeedIn, float pitchSpeedIn) {
        if (from == null || to == null || gcd <= GCD_EPS) {
            return new PipelineStageRecords.WaOut(to, yawSpeedIn, pitchSpeedIn);
        }
        long now = System.currentTimeMillis();
        float g = (float) Math.max(gcd, MIN_GCD);
        retimer(now, g, b10, b11);
        RotValue out = new RotValue(to.yaw + jitterYaw,
            lockPitch ? to.pitch : NursMath.clamp(to.pitch + jitterPitch, -90.0f, 90.0f));   // f_while[4],[5]
        if (b8 && !b9 && !ctx.validity(target, out)) {
            out = fixScan(ctx, target, to, lockPitch);
        }
        float ys = Math.max(0.01f, yawSpeedIn + yawSpeedBump);                              // f_while[6]
        float ps = Math.max(0.01f, pitchSpeedIn + (lockPitch ? 0.0f : pitchSpeedBump));     // f_while[7],[8]
        return new PipelineStageRecords.WaOut(out, ys, ps);
    }

    /** was: Wg.retimer(now, g, bl4, bl5) (line 167). */
    private void retimer(long now, float g, boolean bl4, boolean bl5) {
        if (now < nextRetime) return;
        float boost = (bl4 ? 1.0f : 0.0f) + (bl5 ? 0.55f : 0.0f);                           // f_while[16..19]
        jitterYaw = noise(g * (0.18f + boost * 0.08f));                                     // f_while[20],[21]
        jitterPitch = noise(g * (0.075f + boost * 0.035f));                                 // f_while[22],[23]
        yawSpeedBump = noise(g * (0.2f + boost * 0.11f));                                   // f_while[24],[25]
        pitchSpeedBump = noise(g * (0.1f + boost * 0.05f));                                 // f_while[26],[27]
        nextRetime = now + (long) rng.triangular(bl4 ? 34.0f : 48.0f, bl5 ? 96.0f : 145.0f);  // f_while[28..31]
    }

    /** was: Wg.noise(f) (line 205) — signed jitter ±f·clamp(triangular(0.19,0.83)+dither, 0.08, 0.92). */
    private float noise(float f) {
        float s = rng.signf();                                     // Wj.m_while()
        float r = rng.triangular(0.19f, 0.83f);                    // f_while[32],[33]
        if (r > 0.46f && r < 0.56f) {
            r += rng.signf() * rng.uniform(0.08f, 0.18f);          // f_while[34..37] — mid-band dither
        }
        return s * f * NursMath.clamp(r, 0.08f, 0.92f);            // f_while[38],[39]
    }

    /** was: Wg.fixScan(pa, ORn, cg to, boolean lockPitch) (line 148) — 5-candidate scan. */
    private RotValue fixScan(SpookyContext ctx, NursTarget target, RotValue to, boolean lockPitch) {
        float[] mults = {0.72f, 0.48f, 0.26f, -0.38f, -0.18f};     // f_while[9..13]
        for (float m : mults) {
            RotValue cand = new RotValue(to.yaw + jitterYaw * m,
                lockPitch ? to.pitch : NursMath.clamp(to.pitch + jitterPitch * m, -90.0f, 90.0f));   // f_while[14],[15]
            if (ctx.validity(target, cand)) return cand;
        }
        return to;
    }
}
