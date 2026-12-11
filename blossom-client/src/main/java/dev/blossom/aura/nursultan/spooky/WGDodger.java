package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Learned-pattern dodger with suspicion scoring (heavy WV sibling). Port of Nursultan
 * {@code game.runtime.WG}.
 *
 * <p>34-entry history of (yawQ, pitchQ, deltaYawQ, deltaPitchQ, angleClass), a suspicion score with
 * base 0 and increments 0.55 / 0.26 / 0.45|0.36 / 0.22 plus history quality (caps 0.38 / 0.28 / 0.34,
 * total ≤ +1.34, min cap 1.6), randomized probing (i &lt; 28, mag = i&lt;6 ? i%3+1 : triangular(1,max),
 * sign flip i%2, noise fallback g·clamp(susp·2.2, 0.4, 2.8)).
 */
// was: WG
final class WGDodger {

    private static final int BUFFER = 34;                  // was: f_protected[0..4]
    private static final int MIN_VAL = Integer.MIN_VALUE;  // was: f_try
    private static final double MIN_GCD = 0.035;           // was: f_long[0]
    private static final float DEAD = 1e-4f;               // was: f_double[26],[63],[64],[65]

    private final NursRng rng = new NursRng();             // was: f_super[0] = Wj

    private final int[] bufYawQ = new int[BUFFER];         // was: f_super[1]
    private final int[] bufPitchQ = new int[BUFFER];       // was: f_super[2]
    private final int[] bufDYawQ = new int[BUFFER];        // was: f_super[3]
    private final int[] bufDPitchQ = new int[BUFFER];      // was: f_super[4]
    private final int[] bufCls = new int[BUFFER];          // was: f_super[5]
    private int head;                                      // was: f_super[6]
    private int count;                                     // was: f_super[7]
    private int lastYawQ;                                  // was: f_super[8]
    private int lastPitchQ;                                // was: f_super[9]
    private int lastDYaw;                                  // was: f_super[10]
    private int lastDPitch;                                // was: f_super[11]
    private int lastPrevDYaw;                              // was: f_super[12]
    private int lastPrevDPitch;                            // was: f_super[13]
    private boolean hasHistory;                            // was: f_super[14]

    /** was: WG.m_super() — reset. */
    public void reset() {
        java.util.Arrays.fill(bufYawQ, 0);
        java.util.Arrays.fill(bufPitchQ, 0);
        java.util.Arrays.fill(bufDYawQ, 0);
        java.util.Arrays.fill(bufDPitchQ, 0);
        java.util.Arrays.fill(bufCls, MIN_VAL);
        head = 0; count = 0;
        lastYawQ = 0; lastPitchQ = 0; lastDYaw = 0; lastDPitch = 0; lastPrevDYaw = 0; lastPrevDPitch = 0;
        hasHistory = false;
        rng.reset();
    }

    /**
     * was: WG.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean zeroPitch,
     * boolean b9, boolean b10, boolean b11, boolean b12) (line 701).
     */
    public RotValue solve(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid, RotValue to,
                          double gcd, boolean zeroPitch, boolean b9, boolean b10, boolean b11, boolean b12) {
        if (from == null || mid == null || to == null) return to;
        float g = (float) Math.max(gcd, MIN_GCD);
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = zeroPitch ? 0.0f : to.pitch - from.pitch;                       // f_double[0]
        int qy = quantClass(yawDiff, g);
        int qp = quantClass(pitchDiff, g);
        if (qy == 0 && qp == 0) {
            record(0, 0);
            return (zeroPitch && to.pitch != from.pitch) ? new RotValue(to.yaw, from.pitch) : to;
        }
        float susp = suspicion(qy, qp);
        float thresh = b11 ? 0.34f : 0.48f;                                               // f_double[1],[2]
        RotValue out = to;
        if (susp < thresh || !rng.bernoulli(susp * (b11 ? 0.32f : 0.18f))) {              // f_double[3],[4]
            RotValue cand = probe(ctx, target, from, mid, gcd, g, zeroPitch, b9, b10, b11, b12, qy, qp, susp);
            if (cand != null) out = cand;
        }
        if (zeroPitch && out.pitch != from.pitch) out = new RotValue(out.yaw, from.pitch);
        record(quantClass(RotUtil.yawDelta(from.yaw, out.yaw), g), quantClass(out.pitch - from.pitch, g));
        return out;
    }

    /** was: WG.suspicion(qy, qp) (m_while, line 822). */
    private float suspicion(int qy, int qp) {
        if (!hasHistory) return 0.0f;                                                     // f_double[38]
        int d1 = qy - lastYawQ;
        int d2 = qp - lastPitchQ;
        int e1 = d1 - lastDYaw;
        int e2 = d2 - lastDPitch;
        float s = 0.0f;                                                                   // f_double[39]
        if (qy == lastPrevDYaw && qp == lastPrevDPitch) s += 0.55f;                       // f_double[40]
        if (Math.abs(qy) == Math.abs(lastDYaw) && Math.abs(qp) == Math.abs(lastDPitch)) s += 0.26f;   // f_double[41]
        if (d1 == lastDYaw && d2 == lastDPitch) s += (d1 == 0 && d2 == 0) ? 0.45f : 0.36f; // f_double[42],[43]
        if (e1 == lastPrevDYaw && e2 == lastPrevDPitch) s += 0.22f;                       // f_double[44]
        s += Math.min(0.38f, exactPairCount(qy, qp) * 0.11f);                             // f_double[45],[46]
        s += Math.min(0.28f, yawCount(qy) * 0.07f);                                       // f_double[47],[48]
        s += Math.min(0.34f, deltaPairCount(d1, d2) * 0.12f);                             // f_double[49],[50]
        s += historyQuality();
        return Math.min(1.6f, s);                                                         // f_double[51]
    }

    /** was: WG.historyQuality() (m_long, line 24). */
    private float historyQuality() {
        if (count < 12) return 0.0f;                                                      // f_protected[10]; f_double[52]
        // unique yaw values / abs-pair repeats / delta repeats / duplicate yaw / max run / zero entries
        java.util.HashSet<Integer> uniq = new java.util.HashSet<>();
        int absPairRep = 0, deltaRep = 0, dupYaw = 0, maxRun = 0, run = 0, zero = 0;
        for (int i = 0; i < count; i++) {
            uniq.add(bufYawQ[i]);
            for (int j = 0; j < i; j++) {
                if (Math.abs(bufYawQ[j]) == Math.abs(bufYawQ[i]) && Math.abs(bufPitchQ[j]) == Math.abs(bufPitchQ[i])) { absPairRep++; break; }
                if (bufDYawQ[j] == bufDYawQ[i] && bufDPitchQ[j] == bufDPitchQ[i]) { deltaRep++; break; }
            }
            for (int j = 0; j < i; j++) {
                if (bufYawQ[j] == bufYawQ[i]) { dupYaw++; break; }
            }
            if (i > 0 && bufYawQ[i] == bufYawQ[i - 1] && bufPitchQ[i] == bufPitchQ[i - 1]) {
                run++;
                maxRun = Math.max(maxRun, run);
            } else {
                run = 0;
            }
            if (bufYawQ[i] == 0 && bufPitchQ[i] == 0 && (bufDYawQ[i] != 0 || bufDPitchQ[i] != 0)) zero++;
        }
        float s = 0.0f;                                                                   // f_double[53]
        if (uniq.size() < Math.max(5, count / 4)) s += 0.25f;                             // f_protected[11],[12]; f_double[54]
        if (absPairRep < Math.max(4, count / 5)) s += 0.18f;                              // f_protected[13],[14]; f_double[55]
        if (deltaRep < Math.max(4, count / 5)) s += 0.25f;                                // f_protected[15],[16]; f_double[56]
        if (dupYaw < 3 && count >= 16) s += 0.22f;                                        // f_protected[17],[18]; f_double[57]
        if ((float) maxRun / count > 0.24f) s += 0.28f;                                   // f_double[58],[59]
        if ((float) zero / count > 0.34f) s += 0.34f;                                     // f_double[60],[61]
        return s;
    }

    /** was: WG.probe(...) (line 615). */
    private RotValue probe(SpookyContext ctx, NursTarget target, RotValue from, RotValue mid,
                           double gcd, float g, boolean zeroPitch, boolean b9, boolean b10,
                           boolean b11, boolean b12, int qy, int qp, float susp) {
        float yawDiff = RotUtil.yawDelta(from.yaw, mid.yaw);
        float pitchDiff = zeroPitch ? 0.0f : mid.pitch - from.pitch;                      // f_double[5]
        int dirY = dirSign(qy, yawDiff);
        int dirP = zeroPitch ? 0 : dirSign(qp, pitchDiff);
        int maxYaw = Math.min(9, Math.max(2, Math.round(2.0f + susp * 5.5f + (b12 ? 2.0f : 0.0f))));   // f_protected[5],[6]; f_double[6..9]
        int maxPitch = zeroPitch ? Integer.MIN_VALUE
            : Math.min(5, Math.max(-1, Math.round(1.0f + susp * 3.0f + (b11 ? 1.0f : 0.0f))));          // f_protected[7]; f_transient[15]; f_double[10..13]
        for (int i = 0; i < 28; i++) {                                                    // f_protected[8]=28
            int my = stepMag(i, maxYaw, dirY);
            int mp = zeroPitch ? 0 : stepMag(i + 2, maxPitch, dirP);                      // f_protected[9]
            if (my == 0 && mp == 0) continue;
            RotValue cand = buildStep(from, yawDiff, pitchDiff, gcd, g, qy + my, zeroPitch ? 0 : qp + mp, zeroPitch, susp);
            if (valid(ctx, target, cand, b9, b10) && acceptable(cand, from, g)) return cand;
        }
        // noise fallback
        float fy = rng.uniform(0.0f, g * NursMath.clamp(susp * 2.2f, 0.4f, 2.8f));        // f_double[14],[15],[16]
        float fp = zeroPitch ? 0.0f : rng.uniform(0.0f, g * NursMath.clamp(susp, 0.18f, 1.2f));   // f_double[18],[19]
        RotValue cand = new RotValue(
            from.yaw + quant(RotUtil.yawDelta(mid.yaw, from.yaw) + fy, gcd),
            NursMath.clamp(from.pitch + quant((zeroPitch ? 0.0f : mid.pitch - from.pitch) + fp, gcd), -90.0f, 90.0f));
        return (valid(ctx, target, cand, b9, b10) && acceptable(cand, from, g)) ? cand : null;
    }

    /** was: WG.stepMag(i, max, sign) (line 651). */
    private int stepMag(int i, int max, int sign) {
        if (max <= 0) return 0;                                                           // f_transient[73]
        int mag = i < 6 ? (i % 3 + 1) : rng.intInclusive(1, max);                         // f_protected[21],[22]
        int s = (i % 2 == 0) ? sign : -sign;                                              // f_protected[23]
        if (i >= 10 && rng.bernoulli(DEAD)) s *= -1;                                      // f_protected[24]; f_double[62]
        return mag * s;
    }

    /** was: WG.buildStep(...) (line 484). */
    private RotValue buildStep(RotValue from, float yawDiff, float pitchDiff, double gcd, float g,
                               int qy, int qp, boolean zeroPitch, float susp) {
        float yawStep = clampStep(qy * g, yawDiff, g, true, susp);
        float pitchStep = zeroPitch ? 0.0f : clampStep(qp * g, pitchDiff, g, false, susp);   // f_double[23]
        return new RotValue(from.yaw + quant(yawStep, gcd),
            NursMath.clamp(from.pitch + quant(pitchStep, gcd), -90.0f, 90.0f));           // f_double[24],[25]
    }

    /** was: WG.clampStep(f, f2, f3, bl, f4) (line 666). */
    private float clampStep(float f, float f2, float f3, boolean yawAxis, float susp) {
        if (Math.abs(f2) <= DEAD) {
            float lim = f3 * (yawAxis ? 2.9f : 1.25f) * (0.55f + susp);                   // f_double[27],[28],[29]
            return NursMath.clamp(f, -lim, lim);
        }
        float s = Math.signum(f2);
        if (Math.signum(f) != s && Math.abs(f2) > f3 * 1.15f) f = s * Math.abs(f);        // f_double[30]
        float lim = f3 * rng.triangular(yawAxis ? 2.6f : 1.2f, yawAxis ? 3.0f : 1.25f);   // f_double[31..34]
        float lim2 = Math.max(f3, Math.abs(f2) + lim * (Math.abs(f2) <= f3 * 3.0f ? 0.55f : 0.11f));   // f_double[35..37]
        return NursMath.clamp(f, -lim2, lim2);
    }

    /** was: WG.quant(f, d) (line 682) — GCD floor/ceil with Wj coin. */
    private float quant(float f, double d) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) return f;
        float s = Math.signum(f);
        float q = Math.abs(f) / (float) d;
        int n = Math.max(0, (int) Math.floor(q));
        int n2 = Math.max(n, (int) Math.ceil(q));
        int pick = rng.bernoulli(q - n) ? n2 : n;
        return s * pick * (float) d;
    }

    /** was: WG.acceptable(cand, from, g) (line 493). */
    private boolean acceptable(RotValue cand, RotValue from, float g) {
        int qy = quantClass(RotUtil.yawDelta(from.yaw, cand.yaw), g);
        int qp = quantClass(cand.pitch - from.pitch, g);
        if (qy == 0 && qp == 0) return false;                                             // f_transient[25]
        int d1 = hasHistory ? qy - lastYawQ : 0;
        int d2 = hasHistory ? qp - lastPitchQ : 0;
        int cls = angleClass(qy, qp);
        if (hasHistory && qy == lastPrevDYaw && qp == lastPrevDPitch) return true;        // f_static[29..31]
        if (hasHistory && Math.abs(qy) == Math.abs(lastDYaw) && Math.abs(qp) == Math.abs(lastDPitch)) return true;   // f_static[32..34]
        if (hasHistory && d1 == lastPrevDYaw && d2 == lastPrevDPitch) return true;        // f_static[35..37]
        return absRepeat(qy, qp, false) == 0
            && absRepeat(qy, qp, true) <= 0
            && deltaPairCount(d1, d2) == 0
            && yawCount(cls) <= 0;
    }

    /** was: WG.absRepeat(n, n2, absMode) (line 540). */
    private int absRepeat(int n, int n2, boolean absMode) {
        int hits = 0;
        for (int i = 0; i < count; i++) {
            boolean match = absMode
                ? Math.abs(bufYawQ[i]) == Math.abs(n) && Math.abs(bufPitchQ[i]) == Math.abs(n2)
                : bufYawQ[i] == n && bufPitchQ[i] == n2;
            if (match) hits++;
        }
        return hits;
    }

    /** was: WG.m_static(n, n2) (line 881) — exact (n,n2) pair count over delta buffers. */
    private int deltaPairCount(int n, int n2) {
        int hits = 0;
        for (int i = 0; i < count; i++) {
            if (bufDYawQ[i] == n && bufDPitchQ[i] == n2) hits++;
        }
        return hits;
    }

    /** was: WG.yawCount(n) (line 802). */
    private int yawCount(int n) {
        if (n == MIN_VAL) return 0;
        int hits = 0;
        for (int i = 0; i < count; i++) {
            if (bufYawQ[i] == n) hits++;
        }
        return hits;
    }

    private int exactPairCount(int qy, int qp) {
        int hits = 0;
        for (int i = 0; i < count; i++) {
            if (bufYawQ[i] == qy && bufPitchQ[i] == qp) hits++;
        }
        return hits;
    }

    /** was: WG.record(qy, qp) (line 754). */
    private void record(int qy, int qp) {
        int d1 = hasHistory ? qy - lastYawQ : 0;
        int d2 = hasHistory ? qp - lastPitchQ : 0;
        int e1 = hasHistory ? d1 - lastDYaw : 0;
        int e2 = hasHistory ? d2 - lastDPitch : 0;
        bufYawQ[head] = qy;
        bufPitchQ[head] = qp;
        bufDYawQ[head] = d1;
        bufDPitchQ[head] = d2;
        bufCls[head] = angleClass(qy, qp);
        head = (head + 1) % BUFFER;
        count = Math.min(BUFFER, count + 1);
        lastYawQ = qy; lastPitchQ = qp; lastDYaw = d1; lastDPitch = d2;
        lastPrevDYaw = e1; lastPrevDPitch = e2;
        hasHistory = false;                                                               // f_transient[61]
    }

    /** was: WG.m_try(int,int) angleClass: both 0→0 else round(toDegrees(atan2(|n2|,|n|)) * 8.0). */
    private int angleClass(int qy, int qp) {
        if (qy == 0 && qp == 0) return 0;
        return Math.round((float) NursMath.atan2Deg(Math.abs(qp), Math.abs(qy)) * 8.0f);
    }

    /** was: WG.quantClass(f, f2) (line 577). */
    private int quantClass(float f, float f2) {
        if (Math.abs(f) <= DEAD) return 0;
        return Math.round(f / f2);
    }

    /** was: WG.dirSign(int n, float f) (line 744). */
    private int dirSign(int n, float f) {
        if (n != 0) return Integer.signum(n);
        if (Math.abs(f) > DEAD) return f > 0.0f ? 1 : -1;
        return rng.sign();
    }

    /** was: WG.valid(pa, ORn, cg, b9, b10). */
    private boolean valid(SpookyContext ctx, NursTarget target, RotValue cand, boolean b9, boolean b10) {
        return !(b9 && !b10 && !ctx.validity(target, cand));
    }
}
