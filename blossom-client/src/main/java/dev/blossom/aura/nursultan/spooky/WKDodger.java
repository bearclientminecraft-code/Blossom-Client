package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Light reactive dodge (one-shot per-axis probe). Port of Nursultan {@code game.runtime.WK}.
 *
 * <p>Keeps only the last quantized yaw/pitch; when the current step continues the previous direction
 * (at least one axis unchanged), probes ±1..±4 GCD steps on both axes for the first valid rotation;
 * otherwise returns the target unchanged. clampStep: |f2| <= g*0.85 (yaw) / 0.45 (pitch) → clamp ±g*4/2;
 * else clamp ±max(g, |f2| + g*1.6/0.85).
 */
// was: WK
final class WKDodger {

    private static final double MIN_GCD = 0.035;   // was: f_try[0]
    private static final float DEAD = 1e-4f;       // was: f_while[10],[12],[13]

    private final NursRng rng = new NursRng();

    private int lastYawQ;      // was: f_super[0]
    private int lastPitchQ;    // was: f_super[1]
    private boolean hadLast;   // was: f_super[2]

    /** was: WK.m_super() — reset. */
    public void reset() {
        lastYawQ = 0;
        lastPitchQ = 0;
        hadLast = false;
        rng.reset();
    }

    /**
     * was: WK.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean check, boolean skip) (line 195).
     */
    public RotValue solve(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid, RotValue to,
                          double gcd, boolean check, boolean skip) {
        if (from == null || mid == null || to == null) return to;
        float g = (float) Math.max(gcd, MIN_GCD);
        int qy = quantClass(RotUtil.yawDelta(from.yaw, to.yaw), g);
        int qp = quantClass(to.pitch - from.pitch, g);
        if (!hadLast || !continuing(qy, qp)) {
            store(qy, qp);
            return to;
        }
        RotValue cand = probe(ctx, target, from, mid, gcd, g, check, skip, qy, qp);
        if (cand != null) {
            store(quantClass(RotUtil.yawDelta(from.yaw, cand.yaw), g),
                quantClass(cand.pitch - from.pitch, g));
            return cand;
        }
        store(qy, qp);
        return to;
    }

    /** was: WK.continuing(qy, qp) (line 325) — engaged iff either axis quant repeats last. */
    private boolean continuing(int qy, int qp) {
        return qy == lastYawQ || qp == lastPitchQ;     // f_transient[3]=true / [4]=false
    }

    /** was: WK.store(qy, qp) (line 186). */
    private void store(int qy, int qp) {
        lastYawQ = qy;
        lastPitchQ = qp;
        hadLast = false;                               // f_transient[27]
    }

    /** was: WK.probe(...) (line 280). */
    private RotValue probe(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid,
                           double gcd, float g, boolean check, boolean skip, int qy, int qp) {
        int dirY = dirSign(qy, RotUtil.yawDelta(from.yaw, mid.yaw));
        int dirP = dirSign(qp, mid.pitch - from.pitch);
        boolean sameY = qy == lastYawQ;
        boolean sameP = qp == lastPitchQ;
        int[] yawOffs = sameY ? multipliers(qy, dirY) : new int[]{0, 0};       // f_static[0]=8 / f_transient[11]=2
        int[] pitchOffs = sameP ? multipliers(qp, dirP) : new int[]{0, 0};
        for (int n6 : pitchOffs) {
            for (int n10 : yawOffs) {
                if (n10 == 0 && n6 == 0) continue;
                RotValue cand = step(from, mid, gcd, g, qy + n10, qp + n6);
                if (!valid(ctx, target, cand, check, skip) || !fresh(cand, from, g)) continue;
                return cand;
            }
        }
        return null;
    }

    /** was: WK.m_super(boolean, int) (line 239) — {q, −q, 2q, −2q, 3q, −3q, 4q, −4q}. */
    private int[] multipliers(int q, int dir) {
        return new int[]{dir * q, -dir * q, 2 * dir * q, -2 * dir * q,
            3 * dir * q, -3 * dir * q, 4 * dir * q, -4 * dir * q};
    }

    /** was: WK.step(...) (line 272). */
    private RotValue step(RotValue from, RotValue mid, double gcd, float g, int qy, int qp) {
        float yawDiff = RotUtil.yawDelta(from.yaw, mid.yaw);
        float pitchDiff = mid.pitch - from.pitch;
        float yawStep = clampStep(qy * g, yawDiff, g, true);
        float pitchStep = clampStep(qp * g, pitchDiff, g, false);
        return new RotValue(from.yaw + quant(yawStep, gcd),
            NursMath.clamp(from.pitch + quant(pitchStep, gcd), -90.0f, 90.0f));
    }

    /** was: WK.clampStep(f, f2, f3, bl) (line 257). */
    private float clampStep(float f, float f2, float g, boolean yawAxis) {
        if (Math.abs(f2) <= g * (yawAxis ? 0.85f : 0.45f)) {                // f_while[2],[3]
            float lim = g * (yawAxis ? 4.0f : 2.0f);                        // f_while[4],[5]
            return NursMath.clamp(f, -lim, lim);
        }
        float lim = Math.max(g, Math.abs(f2) + g * (yawAxis ? 1.6f : 0.85f));   // f_while[6..9]
        return NursMath.clamp(f, -lim, lim);
    }

    /** was: WK.fresh(cand, from, g) (line 170) — mirrors continuing: both changed → true. */
    private boolean fresh(RotValue cand, RotValue from, float g) {
        int qy = quantClass(RotUtil.yawDelta(from.yaw, cand.yaw), g);
        int qp = quantClass(cand.pitch - from.pitch, g);
        return !(qy != lastYawQ && qp != lastPitchQ);                      // f_transient[20]=false / [21]=true
    }

    /** was: WK.valid(pa, ORn, cg, check, skip) (line 220). */
    private boolean valid(SpookyContext ctx, NursTarget target, RotValue cand, boolean check, boolean skip) {
        return cand != null && !(check && !skip) && ctx.validity(target, cand);
    }

    /** was: WK.quant(f, gcd) (line 152). */
    private float quant(float f, double gcd) {
        if (Math.abs(f) <= DEAD || gcd <= 1e-5) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }

    /** was: WK.dirSign(int n, float f) (line 303). */
    private int dirSign(int n, float f) {
        if (n != 0) return Integer.signum(n);
        if (Math.abs(f) > DEAD) return f > 0.0f ? 1 : -1;
        return rng.sign();                                                 // f_try[2]=0.5 coin
    }

    /** was: WK.quantClass(f, f2) (line 313). */
    private int quantClass(float f, float f2) {
        if (Math.abs(f) <= DEAD) return 0;
        return Math.round(f / f2);
    }
}
