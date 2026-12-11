package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * 4-mode wobble/strafe compensator. Port of Nursultan {@code game.runtime.pl}.
 *
 * <p>Produces human-like rotation with cross-axis coupling (±hyp⁻¹·state), sine wobble
 * (sin(0.027t) + sin(0.061t)·1.73), three special modes selected by a mode slot, per-mode yaw/pitch
 * modifiers, GCD quantization with anti-pattern crawl (slots 13-16), and persistent Wj-driven
 * envelope re-rolls. Output was: pA(rotation, yawSpeed, pitchSpeed).
 */
// was: pl
final class PlWobble {

    private static final double MIN_GCD = 0.035;      // was: f_static[0]
    private static final double GCD_EPS = 1e-5;       // was: f_static[3],[4],[5]
    private static final float DEAD = 1e-4f;          // was: f_double[23],[24]

    private final NursRng rng = new NursRng();        // was: f_super[0] = Wj

    private long nextRetime;        // was: f_super[1]
    private float envA;             // was: f_super[2]
    private float envB;             // was: f_super[3]
    private float crossScaleYaw;    // was: f_super[4]
    private float crossScalePitch;  // was: f_super[5]
    private float wobAmpYaw;        // was: f_super[6]
    private float wobAmpPitch;      // was: f_super[7]
    private float modeYawDamp;      // was: f_super[8]
    private float modePitchKick;    // was: f_super[9]
    private float crossSign;        // was: f_super[10]
    private float wobblePhase;      // was: f_super[11]
    private int mode;               // was: f_super[12] (0 = none, 1/2/3 special modes)
    private int modeIntA;           // was: f_super[13]
    private int modeIntB;           // was: f_super[14]
    private int crawlYawLast;       // was: f_super[15]
    private int crawlPitchLast;     // was: f_super[16]
    private boolean flag;           // was: f_super[17]

    PlWobble() {
        envA = 0.72f;   // ctor presets (f_double[0..2])
        envB = 0.54f;
        crossSign = 1.0f;
    }

    /** was: pl.m_super() — reset. */
    public void reset() {
        nextRetime = 0L;
        envA = 0.0f; envB = 0.0f; crossScaleYaw = 0.0f; crossScalePitch = 0.0f;
        wobAmpYaw = 0.0f; wobAmpPitch = 0.0f; modeYawDamp = 0.0f; modePitchKick = 0.0f;
        crossSign = 0.0f; wobblePhase = 0.0f;
        mode = 0; modeIntA = 0; modeIntB = 0; crawlYawLast = 0; crawlPitchLast = 0;
        flag = false;
        rng.reset();
    }

    /**
     * was: pl.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean check, boolean skip,
     * boolean m1, boolean m2, boolean m3, boolean m4, float yawSpeedIn, float pitchSpeedIn) (line 445).
     */
    public PipelineStageRecords.PAOut solve(SpookyContext ctx, NursTarget target, RotValue from,
                                            RotValue mid, RotValue to, double gcd, boolean check,
                                            boolean skip, boolean m1, boolean m2, boolean m3, boolean m4,
                                            float yawSpeedIn, float pitchSpeedIn) {
        if (ctx == null || target == null || from == null || mid == null || to == null || !(m1 || m2 || m3 || m4)) {
            return new PipelineStageRecords.PAOut(to, yawSpeedIn, pitchSpeedIn);
        }
        long now = System.currentTimeMillis();
        float g = (float) Math.max(gcd, MIN_GCD);
        retimer(now, g, m1, m2, m3, m4);
        float prevYaw = RotUtil.yawDelta(from.yaw, mid.yaw);
        float prevPitch = mid.pitch - from.pitch;
        float toYaw = RotUtil.yawDelta(from.yaw, to.yaw);
        float toPitch = to.pitch - from.pitch;
        float magYaw = Math.abs(prevYaw) > Math.abs(toYaw) ? prevYaw : toYaw;
        float magPitch = Math.abs(prevPitch) > Math.abs(toPitch) ? prevPitch : toPitch;
        float scale = NursMath.clamp((Math.abs(magYaw) + Math.abs(magPitch) * 1.45f) / 76.0f
            + (m1 ? 0.18f : 0.0f) + (m2 ? 0.24f : 0.0f) + (m4 ? 0.16f : 0.0f), DEAD, 1.18f);   // f_double[13..22]
        float yawStep = gateStep(toYaw, prevYaw, g, true, scale);
        float pitchStep = gateStep(toPitch, prevPitch, g, false, scale);
        float hyp = (float) Math.sqrt(magYaw * magYaw + magPitch * magPitch);
        float crossYaw = hyp > DEAD ? -magPitch / hyp * crossSign : crossSign;
        float crossPitch = hyp > DEAD ? magYaw / hyp * crossSign : -crossSign;
        float s1 = (float) Math.sin(now * 0.027 + wobblePhase);          // f_static[1]
        float s2 = (float) Math.sin(now * 0.061 + wobblePhase * 1.73f);  // f_static[2]; f_double[25]
        float wobble = s1 * 0.62f + s2 * 0.38f;                          // f_double[26],[27]
        yawStep += crossYaw * (g * crossScaleYaw * scale) + wobble * g * wobAmpYaw;
        pitchStep += crossPitch * (g * crossScalePitch * scale) + s2 * g * wobAmpPitch;
        if (mode == 1) {                                                 // mode A
            yawStep -= Math.signum(yawStep) * g * modeYawDamp * NursMath.clamp(scale, 0.25f, 1.0f);
            pitchStep += Math.signum(magPitch == 0.0f ? pitchStep : magPitch) * g * modePitchKick;
        } else if (mode == 2) {                                          // mode B
            yawStep += Math.signum(magYaw == 0.0f ? yawStep : magYaw) * g * rng.triangular(0.65f, 2.6f) * scale;
            pitchStep -= g * rng.triangular(0.35f, 1.45f) * (m2 ? 1.0f : 0.55f);
        } else if (mode == 3) {                                          // mode C
            pitchStep *= rng.triangular(0.62f, 1.28f);
            yawStep *= rng.triangular(0.82f, 1.18f);
        }
        yawStep = combine(yawStep, magYaw, toYaw, g, true, scale);
        pitchStep = combine(pitchStep, magPitch, toPitch, g, false, scale);
        if (Math.abs(pitchStep) <= g * 0.45f && Math.abs(magPitch) > g * 1.1f) {   // f_double[42],[43]
            pitchStep = Math.signum(magPitch) * g * rng.triangular(0.85f, m2 ? 3.4f : 2.1f);
        }
        yawStep = quantAntiPattern(yawStep, gcd, true);
        pitchStep = quantAntiPattern(pitchStep, gcd, false);
        RotValue out = new RotValue(from.yaw + yawStep, NursMath.clamp(from.pitch + pitchStep, -90.0f, 90.0f));
        out = validityFix(ctx, target, from, to, out, gcd, check, skip);
        float magY = Math.abs(RotUtil.yawDelta(from.yaw, out.yaw));
        float magP = Math.abs(out.pitch - from.pitch);
        float ys = quantCeil(Math.max(magY, yawSpeedIn * rng.triangular(0.74f, 1.42f)), gcd, true);
        float ps = quantCeil(Math.max(magP, pitchSpeedIn * rng.triangular(0.62f, 1.28f)), gcd, false);
        return new PipelineStageRecords.PAOut(out, ys, ps);
    }

    /** was: pl.gateStep(f, f2, f3, bl, f5) (line 347) — envelope clamp; f3(f4) slot carries the gcd g. */
    private float gateStep(float f, float f2, float g, boolean yawAxis, float f5) {
        float pick = Math.abs(f2) > DEAD ? f2 : g;                      // f_double[101],[102]
        if (Math.abs(pick) <= DEAD) {
            float lim = g * (yawAxis ? 6.0f : 2.8f) * (0.7f + f5);      // f_double[103..105]
            return NursMath.clamp(f, -lim, lim);
        }
        if (Math.signum(f) != Math.signum(pick) && Math.abs(pick) > g * 2.0f) {   // f_double[106]
            float lim = g * (yawAxis ? 3.2f : 1.6f) * (0.65f + f5 * 0.35f);       // f_double[107..110]
            f = NursMath.clamp(f, -lim, lim);
        }
        float k = yawAxis ? 1.18f : 1.08f;                          // f_double[111],[112]
        float lim2 = g * (yawAxis ? 4.2f : 1.9f) * (0.5f + f5);     // f_double[113..115]
        float lim = Math.abs(pick) * k + lim2;
        return NursMath.clamp(f, -lim, lim);
    }

    /** was: pl.combine(f, f2, f3, bl, f4) (line 432). */
    private float combine(float f, float f2, float f3, float g, boolean yawAxis, float scale) {
        float pick = Math.abs(f2) > DEAD ? f2 : f;                  // f_double[91]
        float k = yawAxis ? modeIntA : modeIntB;                    // f_while[71],[72]
        float out = f * rng.triangular(0.72f, 1.08f) + pick * k * rng.triangular(0.14f, 0.36f);
        if (Math.abs(out) < g && Math.abs(pick) > g * 2.0f) {       // f_double[96]
            out = Math.signum(pick) * g * rng.triangular(yawAxis ? 0.7f : 1.4f, yawAxis ? 4.2f : 1.9f);
        }
        return out;
    }

    /** was: pl.retimer(now, g, m1, m2, m3, m4) (line 368). */
    private void retimer(long now, float g, boolean m1, boolean m2, boolean m3, boolean m4) {
        if (now < nextRetime) return;
        float boost = (m1 ? 0.18f : 0.0f) + (m2 ? 0.32f : 0.0f) + (m3 ? 0.18f : 0.0f) + (m4 ? 0.16f : 0.0f);   // f_double[53..60]
        mode = rng.intInclusive(0, 3);   // was: mode selector re-roll (CFR ambiguity: Wj.m_super(false, 4.0))
        envA = rng.triangular(0.54f, 0.86f + boost * 0.12f);
        envB = rng.triangular(0.38f, 0.68f + boost * 0.08f);
        crossScaleYaw = rng.triangular(0.9f, 4.4f + boost * 2.0f);
        crossScalePitch = rng.triangular(0.32f, 1.9f + boost * 0.85f);
        wobAmpYaw = rng.triangular(0.35f, 2.25f + boost * 0.9f);
        wobAmpPitch = rng.triangular(0.12f, 1.05f + boost * 0.45f);
        modeYawDamp = rng.triangular(0.25f, 1.8f + boost * 0.14f);
        modePitchKick = rng.triangular(0.14f, 1.05f + boost * 0.45f);
        crossSign = rng.bernoulli(0.58f) ? -crossSign : rng.signf();
        wobblePhase = rng.uniform(0.0f, (float) (Math.PI * 2.0));
        nextRetime = now + (long) rng.triangular(m3 ? 45.0f : 68.0f, m3 ? 150.0f : 230.0f);
    }

    /** was: pl.validityFix(pa, ORn, cg from, cg to, cg cand, double gcd, check, skip) (line 409). */
    private RotValue validityFix(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                                 RotValue cand, double gcd, boolean check, boolean skip) {
        if (!check || skip || ctx.validity(target, cand)) return cand;
        float yawDiff = RotUtil.yawDelta(to.yaw, cand.yaw);
        float pitchDiff = cand.pitch - to.pitch;
        float[] mults = {0.86f, 0.64f, 0.42f, 0.24f};               // f_double[116..119]
        for (float m : mults) {
            RotValue out = new RotValue(to.yaw + quantSimple(yawDiff * m, gcd),
                NursMath.clamp(to.pitch + quantSimple(pitchDiff * m, gcd), -90.0f, 90.0f));
            if (ctx.validity(target, out)) return out;
        }
        return ctx.validity(target, to) ? to : from;
    }

    /** was: pl.quantAntiPattern(f, d, bl) (line 649). */
    private float quantAntiPattern(float f, double d, boolean yawAxis) {
        if (Math.abs(f) <= DEAD || d <= GCD_EPS) return f;
        float g = (float) d;
        int n = Math.round(f / g);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        int last = yawAxis ? modeIntA : modeIntB;                   // was: slots 13/14
        int dLast = yawAxis ? crawlYawLast : crawlPitchLast;
        if (n == last || n - last == dLast || Math.abs(n) == Math.abs(last)) {
            int s = (n == 0) ? rng.sign() : (n > 0 ? 1 : -1);
            n += s * rng.intInclusive(1, yawAxis ? 4 : 3);
            if (n == 0) n = s;
        }
        if (yawAxis) {
            modeIntA = n;
            crawlYawLast = n - last;
        } else {
            modeIntB = n;
            crawlPitchLast = n - last;
        }
        flag = false;
        return n * g;
    }

    /** was: pl.quantCeil(f, d, bl) (line 558). */
    private float quantCeil(float f, double d, boolean yawAxis) {
        if (d <= GCD_EPS) return Math.max(yawAxis ? 0.35f : 0.25f, f);
        float k = yawAxis ? 0.35f : 0.25f;
        int n = Math.max(1, Math.round(Math.max(k, f) / (float) d));
        return n * (float) d;
    }

    /** was: pl.quantSimple(f, gcd) (line 497). */
    private float quantSimple(float f, double gcd) {
        if (Math.abs(f) <= DEAD || gcd <= GCD_EPS) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }
}
