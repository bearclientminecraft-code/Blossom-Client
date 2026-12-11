package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Port of Nursultan {@code game.runtime.Wc} — the pattern-memory plan holder consumed by WS
 * ({@link WSSched}): on {@link #feed} it records a 9-step replay plan for yaw and pitch (weights,
 * step sizes, correction factors, speed scales) plus an expiry window; {@link #plan} replays one
 * step per call while the window is open and the replay index has not run out, quantizing the step
 * onto the mouse grid and deriving output speeds.
 *
 * <p>Instance slots ({@code Wc.f_while Object[19]}): [0]=Wj rng, [1]=yaw steps, [2]=pitch steps,
 * [3]=yaw corrections, [4]=pitch corrections, [5]=yaw speed scales, [6]=pitch speed scales,
 * [7]=expiry, [8]=replay length, [9]=replay index, [10]/[11]=last yaw/pitch quantized steps,
 * [12]/[13]=last yaw/pitch speed steps, [14]=intensity, [15]/[16]=yaw/pitch limits, [17]=engaged
 * latch, [18]=active latch.
 */
// was: Wc
final class WcPlanner {

    private static final float MIN_GCD = 0.035f;               // was: f_double[0],[1]
    private static final double QUANT_MIN_GCD = 1.0E-5;        // was: f_double[2]
    private static final float DEAD = 1.0E-4f;                 // was: f_long[100],[115],[118],[119],[123]
    private static final int HISTORY = 9;                      // was: f_static[0..6]
    private static final float PITCH_CLAMP_LO = -90.0f;        // was: f_long[53]
    private static final float PITCH_CLAMP_HI = 90.0f;         // was: f_long[54]

    private final NursRng rng = new NursRng();                 // was: f_while[0] = Wj

    private final float[] yawSteps = new float[HISTORY];       // was: f_while[1]
    private final float[] pitchSteps = new float[HISTORY];     // was: f_while[2]
    private final float[] yawCorr = new float[HISTORY];        // was: f_while[3]
    private final float[] pitchCorr = new float[HISTORY];      // was: f_while[4]
    private final float[] yawSpeedScale = new float[HISTORY];  // was: f_while[5]
    private final float[] pitchSpeedScale = new float[HISTORY];   // was: f_while[6]

    private long expiry;                                       // was: f_while[7]
    private int replayLength;                                  // was: f_while[8]
    private int replayIndex;                                   // was: f_while[9]
    private int lastYawQuant;                                  // was: f_while[10]
    private int lastPitchQuant;                                // was: f_while[11]
    private int lastYawSpeedSteps;                             // was: f_while[12]
    private int lastPitchSpeedSteps;                           // was: f_while[13]
    private float intensity;                                   // was: f_while[14]
    private float yawLimit;                                    // was: f_while[15]
    private float pitchLimit;                                  // was: f_while[16]
    private boolean engaged;                                   // was: f_while[17]
    private boolean active;                                    // was: f_while[18]

    /** was: Wc.m_super(long, cg, cg, cg, double, float, float, boolean, float, boolean) (line 613). */
    void feed(long now, RotValue from, RotValue mid, RotValue to, double gcd, float yawSpeedIn,
              float pitchSpeedIn, boolean bl, float f3, boolean bl2) {
        float g = (float) Math.max(gcd, MIN_GCD);
        float yawFromMid = RotUtil.yawDelta(from.yaw, mid.yaw);
        float pitchFromMid = mid.pitch - from.pitch;
        float yawMidTo = RotUtil.yawDelta(to.yaw, mid.yaw);
        float pitchMidTo = mid.pitch - to.pitch;
        if (Math.abs(yawMidTo) <= g * 0.82736284f) {                            // was: f_long[9]
            yawMidTo = yawFromMid * rng.triangular(0.17263828f, bl ? 0.47263828f : 0.32736284f);   // f_long[10..12]
        }
        if (Math.abs(pitchMidTo) <= g * 0.5273628f) {                           // was: f_long[13]
            pitchMidTo = pitchFromMid * rng.triangular(0.11726373f, bl ? 0.38273627f : 0.26372838f);   // f_long[14..16]
        }
        engaged = bl;
        intensity = f3;
        replayIndex = 0;
        replayLength = bl ? rng.intInclusive(4, 7) : rng.intInclusive(3, 6);    // was: f_static[7..10]
        expiry = now + (long) rng.triangular(bl ? 96.273636f : 136.37263f, bl ? 196.93738f : 264.82736f);   // f_long[17..20]
        lastYawQuant = 0;
        lastPitchQuant = 0;
        lastYawSpeedSteps = 0;
        lastPitchSpeedSteps = 0;
        float yawCap = bl ? 1.9373773f : 1.5273628f;                            // was: f_long[21],[22]
        float pitchCap = bl ? 1.6273628f : 1.3726382f;                          // was: f_long[23],[24]
        yawLimit = Math.max(g * (bl ? 6.8273625f : 4.736284f),                  // was: f_long[25],[26]
            Math.min(yawSpeedIn * yawCap,
                Math.abs(yawFromMid) * 0.7362837f + g * (bl ? 12.827362f : 7.736284f)));   // f_long[27..29]
        pitchLimit = Math.max(g * (bl ? 3.2726383f : 2.1726382f),               // was: f_long[30],[31]
            Math.min(pitchSpeedIn * pitchCap,
                Math.abs(pitchFromMid) * 0.6273628f + g * (bl ? 5.6273627f : 3.5273628f)));   // f_long[32..34]
        buildPlan(yawSteps, yawCorr, yawMidTo, yawFromMid, g, yawLimit, true, bl2);
        buildPlan(pitchSteps, pitchCorr, pitchMidTo, pitchFromMid, g, pitchLimit, false, false);
        buildJitter(yawSpeedScale, bl ? 1.6232324f : 1.0273628f,                // was: f_long[35],[36]
            bl ? 1.9373773f : 1.4273628f, 0.04736283f);                         // f_long[37],[38],[39]
        buildJitter(pitchSpeedScale, bl ? 1.1172637f : 0.9273628f,              // was: f_long[40],[41]
            bl ? 1.6273628f : 1.2637284f, 0.03628373f);                         // f_long[42],[43],[44]
        active = true;
    }

    /** was: Wc.m_super(cg, cg, cg, double, boolean, float, float, long) (line 659) — replay one plan step. */
    WxRecord plan(RotValue from, RotValue mid, RotValue to, double gcd, boolean bl,
                  float yawSpeedIn, float pitchSpeedIn, long now) {
        if (!activeWindow(now)) {
            return WxRecord.inactive(to, yawSpeedIn, pitchSpeedIn);             // was: Wx.m_super(cg4, f, f2)
        }
        float g = (float) Math.max(gcd, MIN_GCD);
        int n = replayIndex;
        replayIndex = n + 1;
        float yawRem = RotUtil.yawDelta(to.yaw, mid.yaw);
        float pitchRem = bl ? 0.0f : mid.pitch - to.pitch;
        float yawStep = yawSteps[n] + yawRem * yawCorr[n]
            + rng.jitterWalk(true, g * (0.26372838f + intensity * 0.6273628f)); // was: f_long[46],[47]
        float pitchStep = bl ? 0.0f
            : pitchSteps[n] + pitchRem * pitchCorr[n]
                + rng.jitterWalk(false, g * (0.11726373f + intensity * 0.32736284f));   // f_long[49],[50]
        yawStep = limitStep(yawStep, yawRem, g, true);
        pitchStep = bl ? 0.0f : limitStep(pitchStep, pitchRem, g, false);
        yawStep = quantize(yawStep, yawRem, gcd, true);
        pitchStep = bl ? 0.0f : quantize(pitchStep, pitchRem, gcd, false);
        RotValue rot = new RotValue(to.yaw + yawStep,
            NursMath.clamp(to.pitch + pitchStep, PITCH_CLAMP_LO, PITCH_CLAMP_HI));
        float yawSpeed = speedSteps(Math.max(
            Math.abs(RotUtil.yawDelta(from.yaw, rot.yaw)) + g,
            yawSpeedIn * yawSpeedScale[n]
                + Math.abs(yawStep) * rng.triangular(0.26372838f, 0.82736284f)),    // f_long[55],[56]
            g, true);
        float pitchSpeed = speedSteps(Math.max(
            Math.abs(rot.pitch - from.pitch) + g,
            pitchSpeedIn * pitchSpeedScale[n]
                + Math.abs(pitchStep) * rng.triangular(0.17263828f, 0.6273628f)),   // f_long[57],[58]
            g, false);
        return new WxRecord(rot, yawStep, pitchStep, yawSpeed, pitchSpeed, true);
    }

    /** was: Wc.m_super(long) (line 467) — active-window gate; deactivates on expiry or exhausted replay. */
    boolean activeWindow(long now) {
        if (!active) {
            return false;
        }
        if (now > expiry || replayIndex >= replayLength) {
            active = false;
            return false;
        }
        return true;
    }

    /** was: Wc.m_super() — full reset. */
    void reset() {
        expiry = 0L;
        replayLength = 0;
        replayIndex = 0;
        lastYawQuant = 0;
        lastPitchQuant = 0;
        lastYawSpeedSteps = 0;
        lastPitchSpeedSteps = 0;
        intensity = 0.0f;
        yawLimit = 0.0f;
        pitchLimit = 0.0f;
        engaged = false;
        active = false;
        for (int i = 0; i < HISTORY; i++) {
            yawSteps[i] = 0.0f;             // was: f_long[3]
            pitchSteps[i] = 0.0f;           // was: f_long[4]
            yawCorr[i] = 0.0f;              // was: f_long[5]
            pitchCorr[i] = 0.0f;            // was: f_long[6]
            yawSpeedScale[i] = 1.0f;        // was: f_long[7]
            pitchSpeedScale[i] = 1.0f;      // was: f_long[8]
        }
        rng.reset();
    }

    /**
     * was: Wc.m_super(float[], float[], float, float, float, float, boolean, boolean) (line 563) —
     * build one axis of the replay plan (steps + correction factors) from weighted random draws.
     */
    private void buildPlan(float[] steps, float[] corr, float remaining, float base, float g,
                           float limit, boolean bl, boolean altFlip) {
        float dir = direction(remaining, base);
        float mag = Math.max(Math.abs(remaining),
            Math.abs(base) * rng.triangular(0.09273628f, bl ? 0.26372838f : 0.17263828f));   // f_long[59..61]
        float amp = dir * (mag * rng.triangular(bl ? 0.43628374f : 0.32736284f,             // f_long[62..65]
                bl ? 0.8726383f : 0.7362837f)
            + g * rng.triangular(bl ? 0.7362837f : 0.26372838f,                             // f_long[66..69]
                bl ? 4.1726384f : 1.7362838f));
        float total = 0.0f;                                                                 // was: f_long[70]
        float[] weights = new float[HISTORY];                                               // was: f_static[11]
        for (int n = 0; n < replayLength; n++) {
            float w = rng.triangular(0.11726373f, 1.0f);                                    // f_long[71],[72]
            if (n == 0 && rng.bernoulli(bl ? 0.42736283f : 0.32736284f)) {                  // f_long[73],[74]
                w += rng.triangular(0.32736284f, 0.9273628f);                               // f_long[75],[76]
            }
            if (n > 1 && rng.bernoulli(0.26372838f)) {                                      // was: f_long[77]; n > f_try[33]=1
                w *= rng.triangular(0.32736284f, 0.7362837f);                               // f_long[78],[79]
            }
            weights[n] = w;
            total += w;
        }
        for (int n = 0; n < replayLength; n++) {
            float sgn = dir;
            if (n > 0 && rng.bernoulli((bl ? 0.17263828f : 0.21736284f) + intensity * 0.06372837f)) {   // f_long[80..82]
                sgn = -sgn;
            }
            if (altFlip && bl && rng.bernoulli(0.32736284f)) {                              // was: f_long[83]
                sgn = -sgn;
            }
            float step = amp * (weights[n] / Math.max(0.001f, total));                      // was: f_long[84]
            float kick = sgn * g * rng.triangular(bl ? 0.21736284f : 0.08273628f,           // f_long[85..90]
                bl ? 2.8273628f + intensity * 1.9273628f : 0.9273628f + intensity * 0.82736284f);
            if (rng.bernoulli(0.38273627f)) {                                               // was: f_long[91]
                kick *= rng.triangular(-0.82736284f, 0.5637284f);                           // f_long[92],[93]
            }
            step = NursMath.clamp(step + kick, -limit, limit);
            steps[n] = continueTrend(step, steps, n, g, bl);
            corr[n] = rng.triangular(bl ? 0.08372837f : 0.06372837f,                        // f_long[94..99]
                bl ? 0.32736284f + intensity * 0.16372837f : 0.23628373f + intensity * 0.12736283f);
        }
    }

    /** was: Wc.m_super(float[], float, float, float) (line 401) — single-array speed-scale jitter build. */
    private void buildJitter(float[] arr, float lo, float hi, float sep) {
        float prev = 0.0f;                                                                  // was: f_long[105]
        for (int i = 0; i < replayLength; i++) {
            float v = rng.triangular(lo, hi);
            if (i > 0 && Math.abs(v - prev) < sep) {
                v += rng.signf() * rng.triangular(sep, sep * 4.736284f);                    // was: f_long[106]
                v = NursMath.clamp(v, lo, hi);
            }
            arr[i] = v;
            prev = v;
        }
    }

    /** was: Wc.m_while(float, float) (line 685) — step direction sign. */
    private float direction(float f, float f2) {
        if (Math.abs(f) > DEAD) {
            return f > 0.0f ? 1.0f : -1.0f;
        }
        if (Math.abs(f2) > DEAD) {
            return f2 > 0.0f ? 1.0f : -1.0f;
        }
        return rng.signf();
    }

    /** was: Wc.m_super(float, float[], int, float, boolean) (line 545) — trend continuation fix. */
    private float continueTrend(float f, float[] steps, int n, float g, boolean bl) {
        if (n <= 0) {
            return f;
        }
        int a = stepIndex(f, g);
        int b = stepIndex(steps[n - 1], g);
        if (a == b || n <= 1) {
            return f;
        }
        if (a - b != b - stepIndex(steps[n - 2], g)) {
            return f;
        }
        float sgn = Math.abs(f) > DEAD ? Math.signum(f) : rng.signf();
        return f + sgn * g * rng.triangular(bl ? 0.6273628f : 0.32736284f,                  // f_long[101..104]
            bl ? 2.1726382f : 1.1726383f);
    }

    /** was: Wc.m_super(float, float) (line 538) — step index on the gcd grid. */
    private int stepIndex(float f, float g) {
        if (Math.abs(f) <= DEAD) {
            return 0;
        }
        return Math.round(f / g);
    }

    /** was: Wc.m_super(float, float, float, boolean) (line 454) — sign-change aware step limiter. */
    private float limitStep(float f, float f2, float g, boolean bl) {
        float cap = bl ? yawLimit : pitchLimit;
        float room = g * (bl ? 3.8273628f + intensity * 3.1726382f                          // f_long[107],[108]
            : 1.6273628f + intensity * 1.3726382f);                                         // f_long[109],[110]
        float lim = Math.abs(f2) + room;
        float mag = Math.abs(f2);
        float turn = bl ? 5.8273625f : 2.7362838f;                                          // f_long[111],[112]
        if (mag > g * turn && Math.signum(f) != Math.signum(f2)) {
            lim = Math.min(lim, room * rng.triangular(0.43628374f, 0.82736284f));           // f_long[113],[114]
        }
        return NursMath.clamp(f, -Math.min(cap, lim), Math.min(cap, lim));
    }

    /** was: Wc.m_super(float, float, double, boolean) (line 505) — gcd quantize with repeat-avoidance. */
    private float quantize(float f, float f2, double d, boolean bl) {
        if (Math.abs(f) <= DEAD || d <= QUANT_MIN_GCD) {
            return f;
        }
        int n2 = Math.round(f / (float) d);
        if (n2 == 0 && Math.abs(f2) > (float) d) {
            n2 = f2 > 0.0f ? 1 : -1;                                                        // was: f_try[38] / f_static[13]
        } else if (n2 == 0) {
            n2 = f > 0.0f ? 1 : -1;                                                         // was: f_try[39] / f_static[14]
        }
        int prev = bl ? lastYawQuant : lastPitchQuant;
        if (n2 == prev && Math.abs(n2) > 1) {
            n2 += n2 > 0 ? rng.intInclusive(-1, 2) : rng.intInclusive(-1, 1);               // f_static[15],[16] / [17],[41]
            if (n2 == 0) {
                n2 = prev > 0 ? 1 : -1;                                                     // f_try[42] / f_static[18]
            }
        }
        if (bl) {
            lastYawQuant = n2;
        } else {
            lastPitchQuant = n2;
        }
        return n2 * (float) d;
    }

    /** was: Wc.m_super(float, float, boolean) (line 483) — output speed in gcd steps with repeat-avoidance. */
    private float speedSteps(float f, float g, boolean bl) {
        int n2 = Math.max(1, Math.round(f / g));
        int prev = bl ? lastYawSpeedSteps : lastPitchSpeedSteps;
        if (n2 == prev) {
            n2 += rng.sign() * rng.intInclusive(1, bl ? 6 : 4);                             // f_try[44]; f_static[19],[20]
            n2 = Math.max(1, n2);
        }
        if (bl) {
            lastYawSpeedSteps = n2;
        } else {
            lastPitchSpeedSteps = n2;
        }
        return n2 * g;
    }
}
