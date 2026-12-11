package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Learned-pattern dodger (octant probing). Port of Nursultan {@code game.runtime.WV}.
 *
 * <p>Tracks quantized (yawStep, pitchStep, angleClass) history in 3 × int[20] ring buffers; when the
 * naive step would repeat a learned pattern (same octant, same (yaw,pitch) pair, or high-repeat
 * class), probes alternative step magnitudes (yaw offsets ±1..3, pitch offsets ±1..2) per axis until a
 * valid, non-pattern rotation is found; final fallback is a randomized extrapolation toward the target
 * (yaw U(0.35,0.85), pitch U(0.2,0.65) GCD steps). Pure RotValue in/out.
 *
 * <p>angleClass = round(deg(atan2(|pitch|,|yaw|)) % 90 * 10).
 */
// was: WV
final class WVDodge {

    private static final int BUFFER = 20;                 // was: f_long[0..2]
    private static final int MIN_VAL = Integer.MIN_VALUE; // was: f_transient sentinel
    private static final float DEAD = 1e-4f;              // was: f_double[11],[13],[14],[15],[16]
    private static final double MIN_GCD = 0.035;          // was: f_try[0]

    private final NursRng rng = new NursRng();            // Wq statics; Wj per-stage noise collapsed into rng

    private final int[] bufYawQ = new int[BUFFER];        // was: f_while[0]
    private final int[] bufPitchQ = new int[BUFFER];      // was: f_while[1]
    private final int[] bufCls = new int[BUFFER];         // was: f_while[2]
    private int head;
    private int count;
    private int lastYawQ;      // was: f_while[3]
    private int lastPitchQ;    // was: f_while[4]
    private int lastAngleCls;  // was: f_while[5]
    private int prevYawQ;      // was: f_while[6]
    private int prevPitchQ;    // was: f_while[7]
    private int repeatA;       // was: f_while[8]
    private int repeatB;       // was: f_while[9]
    private int repeatC;       // was: f_while[10]
    private boolean recorded;  // was: f_while[11]

    /** was: WV.m_super() — reset. */
    public void reset() {
        lastYawQ = 0; lastPitchQ = 0; lastAngleCls = MIN_VAL;
        prevYawQ = 0; prevPitchQ = 0; repeatA = 0; repeatB = 0; repeatC = 0;
        recorded = false;
        head = 0; count = 0;
        java.util.Arrays.fill(bufYawQ, 0);
        java.util.Arrays.fill(bufPitchQ, 0);
        java.util.Arrays.fill(bufCls, 0);
        rng.reset();
    }

    /**
     * was: WV.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean zeroPitch, boolean b9, boolean b10)
     * (line 494).
     */
    public RotValue solve(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid, RotValue to,
                          double gcd, boolean zeroPitch, boolean b9, boolean b10) {
        float g = (float) Math.max(gcd, MIN_GCD);
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = zeroPitch ? 0.0f : to.pitch - from.pitch;                        // f_double[0]
        int qy = quantClass(yawDiff, g);
        int qp = quantClass(pitchDiff, g);
        int cls = angleClass(yawDiff, pitchDiff);
        int prevCls = prevClass(cls);
        if (qy == 0 && qp == 0) {
            lastYawQ = 0; lastPitchQ = 0; lastAngleCls = cls; recorded = true;
            return to;
        }
        boolean repeatPair = recorded && qy == lastYawQ && qp == lastPitchQ;               // f_static[11],[12]
        boolean lastPairMatch = recorded && cls == lastAngleCls && cls != MIN_VAL && (qy != 0 || qp != 0);   // f_static[13..16]
        boolean diagMatch = pairSeen(qy, qp);
        boolean classHot = classCount(cls) >= 2;                                           // f_long[24]
        boolean orthogonal = !zeroPitch && qy != 0 && Math.abs(qy) == Math.abs(qp);        // f_static[15],[16]
        repeatA = repeatPair ? repeatA + 1 : 0;                                            // f_static[17],[18]
        repeatC = repeatPair ? repeatA : 0;                                                // f_protected[23]
        repeatB = lastPairMatch ? repeatB + 1 : 0;                                         // f_static[19],[20]
        if (prevCls != MIN_VAL && cls != MIN_VAL && repeatC > 0) {
            prevPitchQ += 1;                                                               // f_protected[27..30]; f_static[21],[22]
        } else {
            prevPitchQ = 0;
        }
        RotValue out = to;
        if (!(repeatPair || diagMatch) && repeatB < 12                                     // f_static[23]
            && !(repeatC < 2 && !classHot && !orthogonal)) {                               // f_static[24]
            out = probe(ctx, target, from, mid, to, gcd, g, zeroPitch, b9, b10, qy, qp);
            yawDiff = RotUtil.yawDelta(from.yaw, out.yaw);
            pitchDiff = zeroPitch ? 0.0f : out.pitch - from.pitch;                         // f_double[1]
            qy = quantClass(yawDiff, g);
            qp = quantClass(pitchDiff, g);
            cls = angleClass(yawDiff, pitchDiff);
            prevCls = prevClass(cls);
            lastYawQ = (qy == lastYawQ) ? lastYawQ : qy;                                   // f_protected[33..36]
            lastPitchQ = (cls == lastAngleCls) ? lastPitchQ : qp;                          // f_protected[37],[38]
            if (!(prevCls != MIN_VAL && cls != MIN_VAL && prevPitchQ > 0)) prevPitchQ = 0; // f_protected[40..42]
        }
        lastYawQ = qy;
        lastPitchQ = qp;
        lastAngleCls = cls;
        record(qy, qp, cls);
        recorded = false;                                                                  // f_static[28]
        return out;
    }

    /** was: WV.probe(...) (line 405). */
    private RotValue probe(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid, RotValue to,
                           double gcd, float g, boolean zeroPitch, boolean b9, boolean b10, int qy, int qp) {
        int dirY = dirSign(qy, RotUtil.yawDelta(from.yaw, to.yaw));
        int dirP = dirSign(qp, to.pitch - from.pitch);
        int[] yawOffsets = {1, -1, 2, -2, 3, -3};                                          // f_long[4..12]
        int[] pitchOffsets = {1, -1, 2, -2};                                               // f_long[14..18]
        if (!zeroPitch) {
            for (int k : yawOffsets) {
                RotValue cand = step(from, to, gcd, g, qy, qp + dirP * k, false);
                if (valid(ctx, target, cand, b9, b10) && acceptable(cand, from, g)) return cand;
            }
        }
        for (int k : pitchOffsets) {
            RotValue cand = step(from, to, gcd, g, qy + dirY * k, zeroPitch ? 0 : qp, zeroPitch);
            if (valid(ctx, target, cand, b9, b10) && acceptable(cand, from, g)) return cand;
        }
        // randomized fallback
        float fy = RotUtil.yawDelta(from.yaw, mid.yaw);
        float fp = zeroPitch ? 0.0f : mid.pitch - from.pitch;                              // f_double[2]
        fy += dirY * g * rng.uniform(0.35f, 0.85f);                                        // f_try[1],[2]
        fp += zeroPitch ? 0.2f : dirP * g * rng.uniform(0.2f, 0.65f);                      // f_try[3],[4]
        RotValue cand = new RotValue(from.yaw + quant(fy, gcd),
            NursMath.clamp(from.pitch + quant(fp, gcd), -90.0f, 90.0f));                   // f_double[4],[5]
        return valid(ctx, target, cand, b9, b10) ? cand : to;
    }

    /** was: WV.step(...) (line 353). */
    private RotValue step(RotValue from, RotValue to, double gcd, float g, int qy, int qp, boolean zeroPitch) {
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = to.pitch - from.pitch;
        float yawStep = clampStep(qy * g, yawDiff, g);
        float pitchStep = zeroPitch ? 0.0f : clampStep(qp * g, pitchDiff, g);              // f_double[6]
        return new RotValue(from.yaw + quant(yawStep, gcd),
            NursMath.clamp(from.pitch + quant(pitchStep, gcd), -90.0f, 90.0f));            // f_double[7],[8]
    }

    /** was: WV.clampStep(f, f2, f3): |f2| > g*1.15 ? clamp(f, ±max(g, |f2| − g*0.35)) : f. */
    private float clampStep(float f, float f2, float g) {
        if (Math.abs(f2) > g * 1.15f) {                                                    // f_double[9]
            float lim = Math.max(g, Math.abs(f2) - g * 0.35f);                             // f_double[10]
            return NursMath.clamp(f, -lim, lim);
        }
        return f;
    }

    /** was: WV.acceptable(cand, from, g) (line 328). */
    private boolean acceptable(RotValue cand, RotValue from, float g) {
        int qy = quantClass(RotUtil.yawDelta(from.yaw, cand.yaw), g);
        int qp = quantClass(cand.pitch - from.pitch, g);
        int cls = angleClass(RotUtil.yawDelta(from.yaw, cand.yaw), cand.pitch - from.pitch);
        boolean sameAsLast = qy == lastYawQ && qp == lastPitchQ;                           // f_protected[47],[48]
        boolean diag = pairSeen(qy, qp) || classCount(cls) >= 2;
        if (sameAsLast || diag) return false;
        if (qp != 0 && Math.abs(qy) == Math.abs(qp)) return false;                         // f_static[42]
        return true;
    }

    /** was: WV.valid(pa, ORn, cg, checkFlag, skipFlag) (line 315). */
    private boolean valid(SpookyContext ctx, NursTarget target, RotValue cand, boolean checkFlag, boolean skipFlag) {
        return !(checkFlag && !skipFlag && !ctx.validity(target, cand));
    }

    /** was: WV.record(qy, qp, cls) (line 634). */
    private void record(int qy, int qp, int cls) {
        if (cls == MIN_VAL) return;
        bufYawQ[head] = qy;
        bufPitchQ[head] = qp;
        bufCls[head] = cls;
        head = (head + 1) % BUFFER;
        count = Math.min(BUFFER, count + 1);
    }

    /** was: WV.m_while(int cls) — class occurrences in buffer ≥ 2. */
    private int classCount(int cls) {
        if (cls == MIN_VAL) return 0;                                                      // f_static[52]
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (bufCls[i] == cls) n++;
        }
        return n;
    }

    /** was: WV.m_super(int qy, int qp) — exact (yaw,pitch) pair seen before? */
    private boolean pairSeen(int qy, int qp) {
        if (qy == 0 && qp == 0) return false;
        for (int i = 0; i < count; i++) {
            if (bufYawQ[i] == qy && bufPitchQ[i] == qp) return true;
        }
        return false;
    }

    /** was: WV.m_static(int cls) — one-back class distance or MIN_VAL. */
    private int prevClass(int cls) {
        if (cls == MIN_VAL || prevPitchQ != 0) return MIN_VAL;
        return Math.abs(cls - bufCls[(head - 1 + BUFFER) % BUFFER]);
    }

    /** was: WV.dirSign(int n, float f) (line 453). */
    private int dirSign(int n, float f) {
        if (n != 0) return Integer.signum(n);
        if (Math.abs(f) > DEAD) return f > 0.0f ? 1 : -1;
        return rng.sign();                                             // f_try[8]=0.5 coin
    }

    /** was: WV.angleClass(f, f2): both≤1e-4→0 else round(toDegrees(atan2(|pitch|,|yaw|)) % 90 * 10). */
    private int angleClass(float yawDiff, float pitchDiff) {
        if (Math.abs(yawDiff) <= DEAD && Math.abs(pitchDiff) <= DEAD) return 0;
        double deg = NursMath.atan2Deg(Math.abs(pitchDiff), Math.abs(yawDiff));
        return Math.round((float) (deg % 90.0) * 10.0f);
    }

    /** was: WV.m_while(f, f2) quantClass. */
    private int quantClass(float f, float g) {
        if (Math.abs(f) <= DEAD) return 0;
        return Math.round(f / g);
    }

    /** was: WV quant(f, gcd) — standard forced-sign quantizer. */
    private float quant(float f, double gcd) {
        if (Math.abs(f) <= DEAD || gcd <= 1e-5) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }
}
