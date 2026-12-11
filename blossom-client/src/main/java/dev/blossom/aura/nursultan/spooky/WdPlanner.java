package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * 8-step sequence planner. Port of Nursultan {@code game.runtime.Wd}.
 *
 * <p>When triggered (95 ms gate + counter dedup), builds an 8-step plan of per-step yaw/pitch fractions
 * plus clamp/speed envelopes (eight float[8] arrays), then on each tick consumes plan entry n to
 * produce a smooth multi-tick rotation toward the target with pattern-avoidant GCD quantization and
 * validity fallback. Output was: WI(rotation, yawSpeed, pitchSpeed, active).
 */
// was: Wd
final class WdPlanner {

    private static final int PLAN_LEN = 8;                 // was: f_protected[0..8]
    private static final double MIN_GCD = 0.035;           // was: f_long[0],[1]
    private static final float DEAD = 1e-4f;               // was: f_transient[63],[164],[166],[167]
    private static final int MIN_VALUE = Integer.MIN_VALUE; // was: f_double[1]
    private static final long GATE_MS = 95L;               // was: f_interface[1],[2]

    private final NursRng rng = new NursRng();             // was: f_while[0] = Wj

    private final float[] plan1 = new float[PLAN_LEN];     // yaw step fractions    (was: f_while[1])
    private final float[] plan2 = new float[PLAN_LEN];     // pitch step fractions  (was: f_while[2])
    private final float[] plan3 = new float[PLAN_LEN];     // yaw assist/flip       (was: f_while[3])
    private final float[] plan4 = new float[PLAN_LEN];     // pitch assist/flip     (was: f_while[4])
    private final float[] plan5 = new float[PLAN_LEN];     // yaw clamp envelope    (was: f_while[5])
    private final float[] plan6 = new float[PLAN_LEN];     // pitch clamp envelope  (was: f_while[6])
    private final float[] plan7 = new float[PLAN_LEN];     // yaw correction        (was: f_while[7])
    private final float[] plan8 = new float[PLAN_LEN];     // pitch correction      (was: f_while[8])

    private int stepIndex;        // was: state[10] (counter)
    private int planLen;          // was: state[12]
    private int lastCounter;      // was: state[11]
    private int crawlYawLast;     // was: state[13]
    private int crawlPitchLast;   // was: state[14]
    private int crawlYawDelta;    // was: state[15]
    private int crawlPitchDelta;  // was: state[16]
    private long expiry;          // was: state[16] (Long plan expiry)
    private boolean active;       // was: state[17]

    WdPlanner() {
        java.util.Arrays.fill(plan1, 1.0f);
        java.util.Arrays.fill(plan2, 1.0f);
        java.util.Arrays.fill(plan5, 1.0f);
        java.util.Arrays.fill(plan6, 1.0f);
    }

    /** was: Wd.m_super() — reset. */
    public void reset() {
        lastCounter = MIN_VALUE;
        stepIndex = 0; planLen = 0;
        crawlYawLast = 0; crawlPitchLast = 0; crawlYawDelta = 0; crawlPitchDelta = 0;
        expiry = 0L;
        active = false;
        java.util.Arrays.fill(plan1, 1.0f); java.util.Arrays.fill(plan2, 1.0f);
        java.util.Arrays.fill(plan3, 0.0f); java.util.Arrays.fill(plan4, 0.0f);
        java.util.Arrays.fill(plan5, 1.0f); java.util.Arrays.fill(plan6, 1.0f);
        java.util.Arrays.fill(plan7, 0.0f); java.util.Arrays.fill(plan8, 0.0f);
        rng.reset();
    }

    /**
     * was: Wd.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean bl, boolean check,
     * boolean skip, float yawSpeedIn, float pitchSpeedIn, boolean b13, boolean b14, boolean b15)
     * (line 827).
     */
    public PipelineStageRecords.WIResult solve(SpookyContext ctx, NursTarget target, RotValue from,
                                               RotValue mid, RotValue to, double gcd, boolean zeroPitch,
                                               boolean check, boolean skip, float yawSpeedIn, float pitchSpeedIn,
                                               boolean b13, boolean b14, boolean b15) {
        if (ctx == null || target == null || from == null || mid == null || to == null) {
            return PipelineStageRecords.WIResult.inactive(to, yawSpeedIn, pitchSpeedIn);
        }
        long now = System.currentTimeMillis();
        gate(ctx, from, mid, to, gcd, b13, b14, b15, now);
        if (!activeWindow(now)) {
            return PipelineStageRecords.WIResult.inactive(to, yawSpeedIn, pitchSpeedIn);
        }
        stepIndex += 1;
        int n3 = Math.min(stepIndex - 1, planLen - 1);      // plan entry index (clamped read of state[10])
        float g = (float) Math.max(gcd, MIN_GCD);
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = zeroPitch ? 0.0f : to.pitch - from.pitch;                        // f_transient[8]
        if (Math.abs(yawDiff) <= g * 0.35f && Math.abs(pitchDiff) <= g * 0.25f && !(b15 && !zeroPitch)) {
            float prevYaw = RotUtil.yawDelta(from.yaw, mid.yaw);
            float prevPitch = mid.pitch - from.pitch;
            yawDiff += signTransfer(prevYaw, yawDiff) * g * rng.triangular(0.32f, 0.86f);          // f_transient[11],[12]
            pitchDiff += signTransfer(prevPitch, pitchDiff) * g * rng.triangular(0.24f, 0.62f);    // f_transient[13],[14]
        }
        float prevYaw = RotUtil.yawDelta(from.yaw, mid.yaw);
        float prevPitch = zeroPitch ? 0.0f : mid.pitch - from.pitch;                       // f_transient[15]
        float yawStep = yawDiff * plan1[n3] + signTransfer(plan7[n3], yawDiff, prevYaw);
        float pitchStep = zeroPitch ? 0.0f
            : pitchDiff * plan2[n3] + signTransfer(plan8[n3], pitchDiff, prevPitch);       // f_transient[16]
        if (b15) {
            yawStep += plan3[n3] + tierBoost(prevPitch, g, true, n3);
            yawStep = clampSeq(yawStep, yawDiff, prevYaw, g, true);
            pitchStep = zeroPitch ? 0.0f                                                   // f_transient[18]
                : clampSeq(pitchStep + (zeroPitch ? 0.0f : plan4[n3] + tierBoost(prevYaw, g, false, n3)),
                    pitchDiff, prevPitch, g, false);
        }
        yawStep = clampSeq(yawStep, yawDiff, prevYaw, g, true);
        pitchStep = zeroPitch ? 0.0f : clampSeq(pitchStep, pitchDiff, prevPitch, g, false);
        yawStep = quantAntiPattern(yawStep, gcd, true);
        pitchStep = zeroPitch ? 0.0f : quantAntiPattern(pitchStep, gcd, false);
        RotValue out = new RotValue(from.yaw + yawStep, NursMath.clamp(from.pitch + pitchStep, -90.0f, 90.0f));
        out = validityFix(ctx, target, to, out, from, gcd, check, skip);
        float magY = Math.abs(RotUtil.yawDelta(from.yaw, out.yaw));
        float magP = Math.abs(out.pitch - from.pitch);
        float ys = quantCeil(Math.max(magY, yawSpeedIn * plan5[n3]), gcd, true);
        float ps = quantCeil(Math.max(magP, pitchSpeedIn * plan6[n3]), gcd, false);
        return new PipelineStageRecords.WIResult(out, ys, ps, true);
    }

    /** was: Wd.gate(pa, cg, cg, cg, double, b13, b14, b15, now) (line 690). */
    private void gate(SpookyContext ctx, RotValue from, RotValue mid, RotValue to, double gcd,
                      boolean b13, boolean b14, boolean b15, long now) {
        int n = ctx.tickCounter();
        if (lastCounter == MIN_VALUE) {
            lastCounter = n;
            if (n <= 0 || ctx.timer().elapsed() <= GATE_MS) return;
        }
        if (n == lastCounter) return;
        lastCounter = n;
        if (ctx.timer().elapsed() > GATE_MS) return;
        buildPlan(from, mid, to, gcd, b13, b14, b15, now);
    }

    /** was: Wd.activeWindow(now) (line 642). */
    private boolean activeWindow(long now) {
        if (!active) return false;
        if (now > expiry) {          // expire
            active = false;
            return false;
        }
        if (stepIndex < planLen) return false;
        active = false;              // plan fully consumed on this tick
        return true;
    }

    /** was: Wd.buildPlan(from, mid, to, gcd, b13, b14, b15, now) (line 564). */
    private void buildPlan(RotValue from, RotValue mid, RotValue to, double gcd, boolean b13,
                           boolean b14, boolean b15, long now) {
        float g = (float) Math.max(gcd, MIN_GCD);
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = to.pitch - from.pitch;
        float prevYaw = RotUtil.yawDelta(from.yaw, mid.yaw);
        float prevPitch = mid.pitch - from.pitch;
        float yawMag = signTransfer(yawDiff, prevYaw);          // was: m_while(f,f2) 2-arg line 754
        float pitchMag = signTransfer(pitchDiff, prevPitch);
        stepIndex = 0;
        planLen = b15 ? rng.intInclusive(5, 7) : b13 ? rng.intInclusive(5, 7) : rng.intInclusive(4, 7);   // f_protected[9..14]
        expiry = now + (long) rng.triangular(b14 ? 118.0f : 145.0f,                    // f_transient[23..27]
            b15 ? 230.0f : (b13 ? 245.0f : 285.0f));
        crawlYawLast = 0; crawlPitchLast = 0; crawlYawDelta = 0; crawlPitchDelta = 0;
        for (int i = 0; i < planLen; i++) {
            float t = i / (float) Math.max(1, planLen - 1);
            float s = (float) Math.sin(t * Math.PI);
            float head = (i == 0) ? rng.triangular(0.12f, b15 ? 0.24f : (b13 ? 0.18f : 0.14f)) : 0.0f;   // f_transient[28..32]
            float tail = (i >= planLen - 2) ? rng.triangular(0.08f, 0.16f) : 0.0f;                        // f_transient[33..35]
            if (b15) {
                plan1[i] = NursMath.clamp(planTier(i, t, planLen) + s * rng.triangular(0.32f, 0.62f)
                    + head - tail * 0.24f, 0.12f, 0.45f);
                plan2[i] = NursMath.clamp(planTierP(i, t, planLen) + s * rng.triangular(0.16f, 0.42f)
                    - (i == 0 ? rng.triangular(0.25f, 0.86f) : 0.0f), 0.035f, 0.12f);
            } else {
                plan1[i] = NursMath.clamp(rng.triangular(0.28f, 0.68f) + s * rng.triangular(0.16f, 0.42f)
                    + head - tail, 0.42f, 1.08f);
                plan2[i] = NursMath.clamp(rng.triangular(0.24f, 0.55f) + s * rng.triangular(0.12f, 0.28f)
                    - (i == 0 ? rng.triangular(0.18f, 0.42f) : 0.0f), 0.16f, 0.42f);
            }
            if (i > 0 && Math.abs(plan1[i] - plan1[i - 1]) < DEAD) {
                plan1[i] += rng.signf() * rng.triangular(0.42f, 0.78f);       // de-dupe jitter
            }
            if (i > 0 && Math.abs(plan2[i] - plan2[i - 1]) < DEAD) {
                plan2[i] += rng.signf() * rng.triangular(0.35f, 0.72f);
            }
            plan5[i] = yawMag * g * rng.triangular(b15 ? 1.22f : (b13 ? 1.12f : 0.82f),
                b15 ? 1.44f : (b13 ? 1.26f : 1.08f));
            plan6[i] = pitchMag * g * rng.triangular(b15 ? 0.78f : 0.54f,
                b15 ? 1.16f : (b13 ? 1.08f : 0.82f));
            if (i > 0 && rng.bernoulli(0.42f)) {
                plan7[i] = -plan7[i] * rng.triangular(0.68f, 1.22f);
            }
            if (i > 1 && rng.bernoulli(0.34f)) {
                plan8[i] = -plan8[i] * rng.triangular(0.52f, 0.92f);
            }
            if (b15) {
                buildSubPlan(i, t, yawMag, pitchMag, g, planLen);
            } else {
                plan7[i] = rng.triangular(0.12f, b13 ? 0.42f : 0.28f);
                plan8[i] = rng.triangular(0.35f, b13 ? 0.78f : 0.62f);
            }
        }
        active = true;               // was: state[17/18] — plan armed until the window check consumes it
    }

    /** was: Wd.m_super(int,float) planTier (line 814) — yaw tier fractions. */
    private float planTier(int i, float t, int len) {
        if (i == 0) return rng.triangular(0.35f, 0.62f);
        if (i == 1) return rng.triangular(0.12f, 0.42f);
        if (i >= len - 2) return rng.triangular(0.42f, 1.45f);
        return rng.triangular(0.14f, 0.95f) + (float) Math.sin(t * Math.PI * 1.7) * rng.triangular(0.12f, 0.16f);
    }

    /** was: Wd.m_while(int,float) planTierP (line 966) — pitch tier fractions. */
    private float planTierP(int i, float t, int len) {
        if (i == 0) return rng.triangular(0.25f, 0.46f);
        if (i == 1) return rng.triangular(0.10f, 0.30f);
        if (i >= len - 2) return rng.triangular(0.30f, 1.05f);
        return rng.triangular(0.12f, 0.72f) + (float) Math.sin(t * Math.PI * 1.25) * rng.triangular(0.10f, 0.14f);
    }

    /** was: Wd.buildSubPlan(i, t, yawMag, pitchMag, g) (line 909) — sine-shaped correction tiers into slots 7/8. */
    private void buildSubPlan(int i, float t, float yawMag, float pitchMag, float g, int len) {
        float s = (float) Math.sin(t * Math.PI);
        float edge = i >= len - 4 ? -1.0f : 1.0f;                                          // f_transient[120],[121]; f_protected[18]
        float yv = (i == 0 || i == len - 1) ? -pitchMag : pitchMag;                        // f_try[36],[37]
        float pv = (i <= 2) ? -yawMag : yawMag;                                            // f_try[38]
        plan7[i] = yv * g * rng.triangular(0.18f, 0.42f) * (0.12f + s * 0.28f) * edge;
        plan8[i] = pv * g * rng.triangular(0.18f, 0.32f) * (0.42f + s * 0.12f);
        if (i > 0 && Math.abs(plan7[i] - plan7[i - 1]) < g * 0.16f) {
            plan7[i] += yv * g * rng.triangular(0.9f, 1.65f);
        }
        if (i > 0 && Math.abs(plan8[i] - plan8[i - 1]) < g * 0.35f) {
            plan8[i] += pv * g * rng.triangular(0.28f, 0.9f);
        }
    }

    /** was: Wd.quantAntiPattern(f, d, bl) (line 769) — GCD quantize + per-axis anti-pattern crawl. */
    private float quantAntiPattern(float f, double d, boolean yawAxis) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) return f;
        float g = (float) d;
        int n = Math.round(f / g);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        int last = yawAxis ? crawlYawLast : crawlPitchLast;
        int dLast = yawAxis ? crawlYawDelta : crawlPitchDelta;
        if (!(n == last || (n - last == dLast && Math.abs(n) <= 2))) {
            // skip-boost: no crawl
        } else {
            n += (n > 0 ? 1 : -1) * rng.intInclusive(1, yawAxis ? 4 : 3);                  // f_protected[24],[25]
            if (n == 0) n = last >= 0 ? 1 : -1;
        }
        if (yawAxis) {
            crawlYawLast = n;
            crawlYawDelta = n - last;
        } else {
            crawlPitchLast = n;
            crawlPitchDelta = n - last;
        }
        return n * g;
    }

    /** was: Wd.validityFix(pa, ORn, cg to, cg cand, cg from, double gcd, check, skip) (line 731). */
    private RotValue validityFix(SpookyContext ctx, NursTarget target, RotValue to, RotValue cand,
                                 RotValue from, double gcd, boolean check, boolean skip) {
        if (!check || skip || ctx.validity(target, cand)) return cand;
        float yawDiff = RotUtil.yawDelta(from.yaw, cand.yaw);
        float pitchDiff = cand.pitch - from.pitch;
        float[] mults = {0.74f, 0.52f, 0.31f, 0.16f};                                      // f_transient[158..161]
        for (float m : mults) {
            RotValue out = new RotValue(from.yaw + quantSimple(yawDiff * m, gcd),
                NursMath.clamp(from.pitch + quantSimple(pitchDiff * m, gcd), -90.0f, 90.0f));
            if (ctx.validity(target, out)) return out;
        }
        return ctx.validity(target, from) ? from : to;
    }

    /** was: Wd.signTransfer(f, f2, f3) (3-arg, line 754). */
    private float signTransfer(float f, float f2, float f3) {
        float pick = Math.abs(f3) > DEAD ? f3 : f2;
        if (Math.abs(pick) <= DEAD) return f;
        return Math.signum(pick) * Math.abs(f);
    }

    /** was: Wd.m_while(f, f2) signTransfer 2-arg (line 754 variant). */
    private float signTransfer(float f, float f2) {
        float pick = Math.abs(f2) > DEAD ? f2 : f;
        if (Math.abs(pick) <= DEAD) return f;
        return Math.signum(pick) * Math.abs(f);
    }

    /** was: Wd.tierBoost(f, g, bl, n) (m_super(float,double,boolean,int), line 880). */
    private float tierBoost(float f, float g, boolean yawAxis, int n) {
        if (Math.abs(f) <= g * 0.46f) return 0.0f;                                         // f_transient[136],[137]
        float tier = yawAxis
            ? (n <= 1 ? 0.28f : 0.52f)
            : (n <= 2 ? 0.18f : 0.28f);                                                    // f_transient[138..141]
        return Math.signum(f) * g * 0.9f * tier;                                           // f_transient[142]
    }

    /** was: Wd.clampSeq(f, f2, f3, g, bl) (line 979). */
    private float clampSeq(float f, float f2, float f3, float g, boolean yawAxis) {
        float pick = Math.abs(f3) > g ? f3 : f2;
        if (Math.abs(pick) <= DEAD) {
            float lim = g * 2.4f;                                                          // f_transient[151]
            return NursMath.clamp(f, -lim, lim);
        }
        if (Math.signum(f) != Math.signum(pick) && Math.abs(pick) > g * 0.9f) {            // f_transient[153]
            f = Math.signum(pick) * Math.abs(f);
        }
        float lim = Math.abs(pick) + g * rng.triangular(yawAxis ? 0.75f : 1.8f, yawAxis ? 1.6f : 0.9f);   // f_transient[154..157]
        return NursMath.clamp(f, -lim, lim);
    }

    /** was: Wd.quantCeil(f, d, bl) (m_while(float,double,boolean), line 941). */
    private float quantCeil(float f, double d, boolean yawAxis) {
        if (d <= 1e-5) return Math.max(yawAxis ? 0.35f : 0.25f, f);
        float k = yawAxis ? 0.35f : 0.25f;
        int n = Math.max(1, Math.round(Math.max(k, f) / (float) d));
        return n * (float) d;
    }

    /** was: Wd.quantSimple(f, gcd) (line 891). */
    private float quantSimple(float f, double gcd) {
        if (Math.abs(f) <= DEAD || gcd <= 1e-5) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }
}
