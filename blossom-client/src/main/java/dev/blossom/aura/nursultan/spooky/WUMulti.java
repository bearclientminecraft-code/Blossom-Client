package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Generic per-axis jitter/wobble speed multiplier: error-scaled gain 0.82 + sqrt(clamped err/div)·c,
 * wall-clock sine wobble with a per-instance random phase, an occasional 45–125 ms sinusoidal "hump"
 * envelope and mode gains, floor-clamped output. Port of Nursultan {@code game.runtime.WU}.
 *
 * <p>NOTE: pN holds a SINGLE WU instance (state slot 3) shared by the yaw and the pitch axis calls
 * ({@code pN.f_transient[30] == f_transient[31] == 3}) — the phase/hump windows are common to both
 * axes. (shaper_subs.md §4 implied two instances; the constructor proves one.)
 *
 * <p>Original state slots ({@code WU.f_super Object[6]}):
 * [0]=re-arm cooldown until, [1]=hump window start, [2]=hump window end,
 * [3]=hump amplitude A (bl3 axis), [4]=hump amplitude B, [5]=sine phase.
 */
// was: WU
final class WUMulti {
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private final NursRng rng;

    private long cooldownUntil;   // was: f_super[0]
    private long windowStart;     // was: f_super[1]
    private long windowEnd;       // was: f_super[2]
    private float ampA;           // was: f_super[3]
    private float ampB;           // was: f_super[4]
    private float phase;          // was: f_super[5]

    WUMulti(NursRng rng) {
        this.rng = rng;
        // was: WU ctor (+ m_transient() init): slots 0-4 zero, slot5 = Wq.m_super(0, 2π)
        this.cooldownUntil = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.ampA = 0.0f;
        this.ampB = 0.0f;
        this.phase = rng.uniform(0.0f, TWO_PI);
    }

    /** was: WU.m_super() — reset (slots 0-2 = 0, slot3 = slot4 = 0, slot5 = U(0,2π)). */
    void reset() {
        this.cooldownUntil = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.ampA = 0.0f;
        this.ampB = 0.0f;
        this.phase = rng.uniform(0.0f, TWO_PI);
    }

    /**
     * was: WU.m_super(f,f,f,b,b,b) — main entry.
     * pN yaw call: (yawSpeed, yawΔ, frame, var23_17, pi.m_const(), true);
     * pN pitch call: same with pitch values and bl3 = false (single shared instance).
     */
    float apply(float value, float err, float floor, boolean bl, boolean bl2, boolean bl3) {
        long l = System.currentTimeMillis();
        reArm(l, err, floor, bl, bl2);
        float div = bl3 ? 34.0f : 9.0f;                                       // f_try[2]/[3]
        float base = 0.82f                                                    // f_try[6]
            + (float) Math.sqrt(NursMath.clamp(err / div, 0.0f, 1.0f))        // f_try[4]/[5]
            * (bl3 ? 0.44f : 0.32f);                                          // f_try[7]/[8]
        float wob = (float) Math.sin((double) l * (bl3 ? 0.028 : 0.021) + (double) phase)   // f_long[4]/[5]
            * (bl3 ? 0.085f : 0.055f);                                        // f_try[9]/[10]
        float hump = envelope(l, bl3);
        float g1 = bl2 ? (bl3 ? 1.16f : 1.08f) : 1.0f;                        // f_try[11..13]
        float g2 = bl ? (bl3 ? 1.08f : 1.04f) : 1.0f;                         // f_try[14..16]
        return Math.max(floor, value * Math.max(0.72f, base + wob) * hump * g1 * g2);   // f_try[17]
    }

    /** was: WU.m_super(long,b) — hump envelope over [windowStart, windowEnd). */
    private float envelope(long l, boolean bl3) {
        if (l < windowStart) {
            return 1.0f;
        }
        if (l >= windowEnd) {
            return 1.0f;
        }
        float p = NursMath.clamp((l - windowStart)
            / (float) Math.max(1L, windowEnd - windowStart), 0.0f, 1.0f);
        return 1.0f + (float) Math.sin((double) p * Math.PI) * (bl3 ? ampA : ampB);
    }

    /** was: WU.m_super(long,f,f,b,b) — hump re-arm scheduler. */
    private void reArm(long l, float err, float floor, boolean bl, boolean bl2) {
        if (l < cooldownUntil) {          // proceed only when l ≥ cooldown AND l ≥ previous window end
            return;                       // (the second bound is the expired window end — net gate is the
        }                                 //  cooldown; see shaper_subs.md §10.3)
        if (l < windowEnd) {
            return;
        }
        boolean trigger = err > floor * (bl2 ? 2.4f : 4.0f);    // f_try[18]/[19]
        if (!trigger && !bl) {
            return;
        }
        float prob = bl2 ? 0.62f : (bl ? 0.48f : 0.24f);        // f_try[20..22]
        if (!rng.bernoulli(prob)) {                              // was: Math.random() > prob
            this.cooldownUntil = l + (long) rng.uniform(85.0f, 210.0f);   // failed roll → retry sooner
            return;
        }
        this.ampA = rng.uniform(bl2 ? 0.26f : 0.16f, bl ? 0.72f : 0.48f);   // f_long[8..11]
        this.ampB = rng.uniform(0.08f, bl ? 0.32f : 0.22f);                 // f_long[12..14]
        this.phase = rng.uniform(0.0f, TWO_PI);                             // f_long[15]/[16]
        this.windowStart = l;
        this.windowEnd = l + (long) rng.uniform(45.0f, 125.0f);             // f_long[17]/[18]
        this.cooldownUntil = l + (long) rng.uniform(135.0f, 360.0f);        // f_long[19]/[20]
    }
}
