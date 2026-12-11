package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Learned-pattern dodger with hashed history + speed crawler. Port of Nursultan {@code game.runtime.WR}.
 *
 * <p>Stores hashed (yaw,pitch) pair keys {@code (q+32768)*65537 ^ (q2+32768)} plus raw quantized
 * values/deltas in 10 × int[18] ring buffers, detects exact and "one-back linear extrapolation"
 * repeats, runs an int-space speed crawler U(1.3726+i/2, 2.17|4.37) nudging quantized step magnitudes
 * away from learned positions. Output was: Wn(rotation, yawSpeed, pitchSpeed).
 */
// was: WR
final class WRHash {

    private static final int BUFFER = 18;                   // was: f_try[0..10]
    private static final double MIN_GCD = 0.035;            // was: f_transient[0],[3],[4]
    private static final float DEAD = 1e-4f;                // was: f_long[52], f_double[37]

    private final NursRng rng = new NursRng();              // was: f_while[0] = Wj

    // was: f_while[1..10] — 10 × int[18] buffers
    private final int[] bufHashYP = new int[BUFFER];        // hash(yawQ, pitchQ)
    private final int[] bufHashSpeed = new int[BUFFER];     // hash(speedYawQ, speedPitchQ)
    private final int[] bufYawQ = new int[BUFFER];
    private final int[] bufPitchQ = new int[BUFFER];
    private final int[] bufDYawQ = new int[BUFFER];
    private final int[] bufDPitchQ = new int[BUFFER];
    private final int[] bufSpeedYawQ = new int[BUFFER];
    private final int[] bufSpeedPitchQ = new int[BUFFER];
    private final int[] bufDSpeedYawQ = new int[BUFFER];
    private final int[] bufDSpeedPitchQ = new int[BUFFER];

    private long nextRetime;        // was: f_while[11]
    private float yawBiasBase;      // was: f_while[12]
    private float pitchBiasBase;    // was: f_while[13]
    private float speedYawGain;     // was: f_while[14]
    private float speedPitchGain;   // was: f_while[15]
    private int head;               // was: f_while[16]
    private int count;              // was: f_while[17]
    private int lastYawQ;           // was: f_while[18]
    private int lastPitchQ;         // was: f_while[19]
    private int lastSpeedYawQ;      // was: f_while[20]
    private int lastSpeedPitchQ;    // was: f_while[21]
    private boolean flag;           // was: f_while[22]

    /** was: WR.m_super() — reset. */
    public void reset() {
        nextRetime = 0L;
        yawBiasBase = 0.0f; pitchBiasBase = 0.0f; speedYawGain = 0.0f; speedPitchGain = 0.0f;
        head = 0; count = 0;
        lastYawQ = 0; lastPitchQ = 0; lastSpeedYawQ = 0; lastSpeedPitchQ = 0;
        flag = false;
        for (int[] b : new int[][]{bufHashYP, bufHashSpeed, bufYawQ, bufPitchQ, bufDYawQ, bufDPitchQ,
            bufSpeedYawQ, bufSpeedPitchQ, bufDSpeedYawQ, bufDSpeedPitchQ}) {
            java.util.Arrays.fill(b, 0);
        }
        rng.reset();
    }

    /**
     * was: WR.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean zeroPitch, boolean useValidity,
     * boolean skipValidity, boolean b11, boolean b12, float yawSpeedIn, float pitchSpeedIn) (line 661).
     */
    public PipelineStageRecords.WnOut solve(SpookyContext ctx, NursTarget target, RotValue from,
                                            RotValue mid, RotValue to, double gcd, boolean zeroPitch,
                                            boolean useValidity, boolean skipValidity, boolean b11,
                                            boolean b12, float yawSpeedIn, float pitchSpeedIn) {
        if (from == null || mid == null || to == null) {
            return new PipelineStageRecords.WnOut(to, yawSpeedIn, pitchSpeedIn);
        }
        long now = System.currentTimeMillis();
        float g = (float) Math.max(gcd, MIN_GCD);
        retimer(now, g, b11, b12);
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = zeroPitch ? 0.0f : to.pitch - from.pitch;
        float prevYaw = RotUtil.yawDelta(from.yaw, mid.yaw);
        float prevPitch = mid.pitch - from.pitch;
        float yawBias = yawBiasBase + rng.uniform(0.0f,
            g * (0.263728f + (b11 ? 0.327362f : 0.263728f)));                              // f_long[5..7]
        float pitchBias = zeroPitch ? 0.0f                                                 // f_long[8]
            : pitchBiasBase + rng.uniform(0.0f, g * (0.127362f + (b12 ? 0.172638f : 0.0f)));           // f_long[9..11]
        yawDiff = clampStep(yawDiff + yawBias, prevYaw, g, false, false);
        pitchDiff = zeroPitch ? 0.0f : clampStep(pitchDiff + pitchBias, prevPitch, g, false, false);
        yawDiff = quantAntiPattern(yawDiff, gcd, true);
        pitchDiff = zeroPitch ? 0.0f : quantAntiPattern(pitchDiff, gcd, false);
        PipelineStageRecords.WiPair pair = crawlAvoid(yawDiff, pitchDiff, prevYaw, prevPitch, gcd, zeroPitch, b11 || b12);
        yawDiff = pair.yaw();
        pitchDiff = zeroPitch ? 0.0f : pair.pitch();
        yawDiff = quantAntiPattern(yawDiff, gcd, false);
        pitchDiff = zeroPitch ? 0.0f : quantAntiPattern(pitchDiff, gcd, false);
        RotValue out = new RotValue(from.yaw + yawDiff, NursMath.clamp(from.pitch + pitchDiff, -90.0f, 90.0f));
        if (useValidity && !skipValidity && ctx != null && !ctx.validity(target, out)) {
            out = validityFix(ctx, target, from, to, yawDiff, pitchDiff, gcd, zeroPitch);
            yawDiff = RotUtil.yawDelta(from.yaw, out.yaw);
            pitchDiff = zeroPitch ? 0.0f : out.pitch - from.pitch;
        }
        float minStep = Math.max(0.004f, g * 0.183728f);                                   // f_long[17],[18]
        float sy = Math.max(Math.abs(yawDiff) + minStep, yawSpeedIn * (1.0f + speedYawGain));
        float yawSpeed = speedCrawl(sy, minStep, true, b11 || b12);
        float sp = Math.max(Math.abs(pitchDiff) + minStep, pitchSpeedIn * (1.0f + speedPitchGain));
        float pitchSpeed = speedCrawl(sp, minStep, false, b11 || b12);
        record(yawDiff, pitchDiff, yawSpeed, pitchSpeed, gcd, minStep);
        return new PipelineStageRecords.WnOut(out, yawSpeed, pitchSpeed);
    }

    /** was: WR.retimer(now, g, b11, b12) (line 578). */
    private void retimer(long now, float g, boolean b11, boolean b12) {
        if (now < nextRetime) return;
        float boost = (b11 ? 1.0f : 0.42f) + (b12 ? 0.36f : 0.14f);                        // f_long[21..24]
        yawBiasBase = rng.triangular(-g * (0.263728f + boost * 0.027362f), g * (0.327362f + boost * 0.043728f));
        pitchBiasBase = rng.triangular(-g * (0.127362f + boost * 0.018273f), g * (0.172638f + boost * 0.092736f));
        speedYawGain = rng.triangular(-0.083728f - boost * 0.027362f, 0.117263f + boost * 0.043728f);
        speedPitchGain = rng.triangular(0.018273f - boost * 0.063728f, 0.092736f + boost * 0.027362f);
        nextRetime = now + (long) (rng.triangular(b11 ? 4.372638f : 2.172638f, b12 ? 2.827362f : 1.372638f) * 1000.0f);
    }

    /** was: WR.clampStep(f, f2, f3, bl, bl2) (line 864). */
    private float clampStep(float f, float f2, float f3, boolean bl, boolean bl2) {
        if (Math.abs(f2) <= DEAD) {
            float lim = f3 * (bl ? 0.68f : 0.64f);
            return NursMath.clamp(f, -lim, lim);
        }
        float lim = Math.abs(f2) + f3 * (bl ? 0.82f : 0.46f) * (bl2 ? 0.28f : 0.22f);
        return NursMath.clamp(f, -lim, lim);
    }

    /** was: WR.quantAntiPattern(f, d, bl) (line 764). */
    private float quantAntiPattern(float f, double d, boolean yawAxis) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) return f;
        float g = (float) d;
        int n = Math.round(f / g);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        int last = yawAxis ? lastYawQ : lastPitchQ;
        if (n == last || (n - last == lastDelta(yawAxis) && Math.abs(n) > DEAD)) {
            // skip (already anti-pattern-safe)
        } else if (absCount(n, yawAxis) <= 2) {
            int s = (n == 0) ? rng.sign() : (n > 0 ? 1 : -1);
            n += s * rng.intInclusive(1, yawAxis ? 2 : 3);
            if (n == 0) n = s;
        }
        return n * g;
    }

    /** was: WR.crawlAvoid(...) (line 975). */
    private PipelineStageRecords.WiPair crawlAvoid(float yawDiff, float pitchDiff, float prevYaw,
                                                   float prevPitch, double gcd, boolean zeroPitch, boolean bl2) {
        if (gcd <= 1e-5) return new PipelineStageRecords.WiPair(yawDiff, pitchDiff);
        float g = (float) Math.max(gcd, MIN_GCD);
        float y = yawDiff;
        float p = zeroPitch ? 0.0f : pitchDiff;
        for (int i = 0; i < 8 && patternHit(y, p, gcd, zeroPitch); i++) {                  // f_try[16]=8
            int qy = signPick(prevYaw, y);
            int qsp = zeroPitch ? 0 : signPick(prevPitch, p);
            float ky = qy * (float) gcd * rng.triangular(0.75f + i * 0.24f, bl2 ? 4.8f : 3.2f);
            float kp = zeroPitch ? 0.0f
                : qsp * (float) gcd * rng.triangular(1.75f + i * 0.38f, bl2 ? 1.15f : 0.55f);
            if ((i & 1) == 0 && !zeroPitch) kp = -kp * rng.triangular(0.42f, 0.8f);
            if (i >= 2 && rng.bernoulli(0.42f)) ky = -ky * rng.triangular(0.35f, 0.8f);
            y = clampStep(y + ky, prevYaw, g, false, bl2);
            p = zeroPitch ? 0.0f : clampStep(p + kp, prevPitch, g, false, bl2);
            y = quantSimple(y, gcd);
            p = zeroPitch ? 0.0f : quantSimple(p, gcd);
        }
        return new PipelineStageRecords.WiPair(y, p);
    }

    /** was: WR.patternHit(f, f2, d, bl) (line 798) — main pattern detector with extrapolation repeat. */
    private boolean patternHit(float f, float f2, double d, boolean zeroPitch) {
        int qy = quantClass(f, d);
        int qp = zeroPitch ? Integer.MIN_VALUE : quantClass(f2, d);
        if (qy == 0 && qp == 0) return false;
        int d1 = flag ? qy - lastYawQ : 0;
        int d2 = flag && !zeroPitch ? qp - lastPitchQ : 0;
        if (flag && qy == lastSpeedYawQ && qp == lastSpeedPitchQ) return true;             // pair/delta last-state compare
        if (flag && d1 == lastDYaw1Back() && d2 == lastDPitch1Back() && Math.abs(qy) + Math.abs(qp) > DEAD) return true;
        int hitExact = 0;
        for (int i = 0; i < count; i++) {
            if (bufYawQ[i] == qy && bufPitchQ[i] == qp) hitExact++;
        }
        if (hitExact > 0) return true;
        if (count < 4) return false;
        int i1 = (head - 1 + BUFFER) % BUFFER;
        int i2 = (head - 2 + BUFFER) % BUFFER;
        int ex1 = qy - bufYawQ[i1];
        int ex2 = qp - bufPitchQ[i1];
        int ey1 = bufDYawQ[i1] - bufDYawQ[i2];
        int ey2 = bufDPitchQ[i1] - bufDPitchQ[i2];
        return ex1 == ey1 && ex2 == ey2 && !(ex1 == 0 && ex2 == 0);
    }

    /** was: WR.speedCrawl(f, minStep, bl, bl2) (line 606) — int-space crawler. */
    private float speedCrawl(float f, float minStep, boolean yawAxis, boolean bl2) {
        int n = (int) Math.max(DEAD, Math.round(f / minStep));
        int last = yawAxis ? lastSpeedYawQ : lastSpeedPitchQ;
        for (int i = 0; i < 7 && speedPatternHit(n, yawAxis); i++) {                       // f_try[29]=7
            int step = dirPick(n, last, yawAxis);
            n += step * (int) rng.uniform(1.372638f + i / 2.0f, bl2 ? 4.372638f : 2.172638f);
            n = (int) Math.max(DEAD, n);
        }
        return n * minStep;
    }

    /** was: WR.speedPatternHit(n, bl) (line 1027). */
    private boolean speedPatternHit(int n, boolean yawAxis) {
        int last = yawAxis ? lastSpeedYawQ : lastSpeedPitchQ;
        int d = n - last;
        if (n == last || (d == lastDelta(yawAxis) && Math.abs(d) <= 2)) return true;
        int hitEq = 0;
        int[] vBuf = yawAxis ? bufSpeedYawQ : bufSpeedPitchQ;
        int[] dBuf = yawAxis ? bufDSpeedYawQ : bufDSpeedPitchQ;
        for (int i = 0; i < count; i++) {
            if (vBuf[i] == n) hitEq++;
        }
        if (hitEq > 0) return true;
        if (count >= 4) {
            int i1 = (head - 1 + BUFFER) % BUFFER;
            int i2 = (head - 2 + BUFFER) % BUFFER;
            if (n - vBuf[i2] == vBuf[i2] - vBuf[i1]) return true;      // linear extrapolation repeat
        }
        return false;
    }

    /** was: WR.dirPick(n, last, bl) (m_super(int,int,boolean), line 1013). */
    private int dirPick(int n, int last, boolean yawAxis) {
        if (n > last) return rng.bernoulli(0.68f) ? 1 : -1;
        if (n < last) return rng.bernoulli(0.68f) ? -1 : 1;
        return -Integer.signum(absCount(n, yawAxis) + rng.sign());
    }

    /** was: WR.record(...) (line 928). */
    private void record(float yawDiff, float pitchDiff, float yawSpeed, float pitchSpeed, double gcd, float minStep) {
        int qy = quantClass(yawDiff, gcd);
        int qp = quantClass(pitchDiff, gcd);
        int d1 = flag ? qy - lastYawQ : 0;
        int sqy = Math.round(yawSpeed / minStep);
        int sqp = Math.round(pitchSpeed / minStep);
        int sd1 = flag ? sqy - lastSpeedYawQ : 0;
        bufHashYP[head] = (qy + 32768) * 65537 ^ (qp + 32768);                             // f_protected[0..2]
        bufHashSpeed[head] = (sqy + 32768) * 65537 ^ (sqp + 32768);                        // f_protected[3..5]
        bufYawQ[head] = qy;
        bufPitchQ[head] = qp;
        bufDYawQ[head] = d1;
        bufDPitchQ[head] = flag ? qp - lastPitchQ : 0;
        bufSpeedYawQ[head] = sqy;
        bufSpeedPitchQ[head] = sqp;
        bufDSpeedYawQ[head] = sd1;
        bufDSpeedPitchQ[head] = flag ? sqp - lastSpeedPitchQ : 0;
        head = (head + 1) % BUFFER;
        count = Math.min(BUFFER, count + 1);
        lastYawQ = qy; lastPitchQ = qp; lastSpeedYawQ = sqy; lastSpeedPitchQ = sqp;
        flag = false;
    }

    /** was: WR.validityFix(pa, ORn, cg from, cg to, float yawDiff, float pitchDiff, double gcd, zeroPitch) (line 877). */
    private RotValue validityFix(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                                 float yawDiff, float pitchDiff, double gcd, boolean zeroPitch) {
        float[] mults = {0.82f, 0.64f, 0.46f, 0.28f, -0.22f};                              // f_long[72..76]
        for (float m : mults) {
            float y = from.yaw + quantSimple(yawDiff * m, gcd);
            float dp = zeroPitch ? 0.0f : quantSimple(pitchDiff * m, gcd);
            RotValue cand = new RotValue(y, NursMath.clamp(from.pitch + dp, -90.0f, 90.0f));
            if (ctx.validity(target, cand)) return cand;
        }
        return to;
    }

    /** was: WR.quantSimple(f, gcd) (line 899). */
    private float quantSimple(float f, double gcd) {
        if (Math.abs(f) <= DEAD || gcd <= 1e-5) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }

    /** was: WR.m_while(float,double) quantClass (line 1085). */
    private int quantClass(float f, double d) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) return 0;
        int n = Math.round(f / (float) d);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n;
    }

    /** was: WR.m_super(float,float) sign quantClass (line 914). */
    private int signPick(float f, float f2) {
        if (Math.abs(f) > DEAD) return f > 0.0f ? 1 : -1;
        if (Math.abs(f2) > DEAD) return f2 > 0.0f ? 1 : -1;
        return rng.sign();
    }

    /** was: WR.absCount(n, bl) (line 595). */
    private int absCount(int n, boolean yawAxis) {
        int[] buf = yawAxis ? bufYawQ : bufPitchQ;
        int hits = 0;
        for (int i = 0; i < count; i++) {
            if (buf[i] == n || Math.abs(buf[i]) == Math.abs(n)) hits++;
        }
        return hits;
    }

    /** was: WR.lastDelta(bl) (m_super(boolean), line 963). */
    private int lastDelta(boolean yawAxis) {
        if (count == 0) return 0;
        int[] dBuf = yawAxis ? bufDSpeedYawQ : bufDSpeedPitchQ;
        return dBuf[(head - 1 + BUFFER) % BUFFER];
    }

    /** was: WR.lastD1()/lastD2() — one-back reads of the delta buffers. */
    private int lastDYaw1Back() {
        if (count == 0) return 0;
        return bufDYawQ[(head - 1 + BUFFER) % BUFFER];
    }

    private int lastDPitch1Back() {
        if (count == 0) return 0;
        return bufDPitchQ[(head - 1 + BUFFER) % BUFFER];
    }
}
