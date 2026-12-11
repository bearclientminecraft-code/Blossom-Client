package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Yaw trigger: occasionally (probability-gated) multiplies the proposed yaw step by a random
 * 1.34–2.2 factor for a 42–148 ms window — a discrete trigger/correct event.
 * Port of Nursultan {@code game.runtime.WY}.
 *
 * <p>Original state slots ({@code WY.f_super Object[3]}):
 * [0]=trigger validity deadline (multiplier applies while now &lt; slot0), [1]=cooldown until,
 * [2]=armed multiplier.
 *
 * <p>DEVIATION vs shaper_subs.md §6: the re-arm gate compares the YAW ERROR against floor·3.0
 * (the 4th re-arm argument is the yaw error, not the step), and the probability bonus (+0.1) and
 * multiplier high-bound pick (≥9.0) likewise key off the yaw error, not the step. The decompiled
 * argument wiring wins.
 */
// was: WY
final class WYTrigger {
    /** Result record. Port of Nursultan {@code game.runtime.WT}: m_while()=step, m_super()=triggered. */
    record WtResult(float step, boolean triggered) {}

    private static final float JITTER_EPS = 9.7137E-4f;   // was: f_try[11]

    private final NursRng rng;

    private long validUntil;       // was: f_super[0]
    private long cooldownUntil;    // was: f_super[1]
    private float multiplier;      // was: f_super[2]

    WYTrigger(NursRng rng) {
        this.rng = rng;
        // was: WY ctor (+ m_while() init): slots 0-1 = 0, slot2 = f_long[0] = 1.0
        this.validUntil = 0L;
        this.cooldownUntil = 0L;
        this.multiplier = 1.0f;
    }

    /** was: WY.m_super() — reset. */
    void reset() {
        this.validUntil = 0L;
        this.cooldownUntil = 0L;
        this.multiplier = 1.0f;    // was: f_long[1]
    }

    /** was: WY.m_super(f,f,f,b,b,b) — main entry. pN call: (baseYawStep, yawΔ, frame, var23_17, fastMode, pw.armed). */
    WtResult trigger(float step, float yawDelta, float floor, boolean bl, boolean bl2, boolean bl3) {
        long l = System.currentTimeMillis();
        reArm(l, yawDelta, floor, bl, bl2, bl3);
        if (l >= validUntil) {
            return new WtResult(step, false);
        }
        return new WtResult(step * multiplier, true);
    }

    /** was: WY.m_super(long,f,f,b,b,b) — trigger scheduler. */
    private void reArm(long l, float yawDelta, float floor, boolean bl, boolean bl2, boolean bl3) {
        if (l < validUntil) {          // not past the eval time
            return;
        }
        if (l < cooldownUntil) {       // still cooling down
            return;
        }
        if (!(yawDelta <= floor * 3.0f)) {   // was: !(f <= f2 * f_long[2]); f=yawΔ, f2=floor — see class doc
            return;
        }
        float p = prob(bl, bl2, bl3, yawDelta);
        if (!rng.bernoulli(p)) {       // was: Math.random() > p
            this.cooldownUntil = l + (long) rng.uniform(45.0f, bl2 ? 135.0f : 95.0f);   // f_try[0..2]
            return;
        }
        this.multiplier = mult(bl, bl2, bl3, yawDelta);
        this.validUntil = l + (long) rng.uniform(bl3 ? 42.0f : 58.0f, bl3 ? 92.0f : 148.0f);    // f_try[3..6]
        this.cooldownUntil = l + (long) rng.uniform(bl ? 95.0f : 145.0f, bl2 ? 360.0f : 280.0f); // f_try[7..10]
    }

    /** was: WY.m_while(b,b,b,f) — trigger probability. */
    private float prob(boolean bl, boolean bl2, boolean bl3, float yawDelta) {
        float p = bl3 ? 0.72f : (bl ? 0.58f : 0.38f);   // f_long[3..5]
        if (bl2) {
            p += 0.2f;                                  // f_long[6]
        }
        if (yawDelta >= 7.0f) {                         // f_long[7]
            p += 0.1f;                                  // f_long[8]
        }
        return Math.min(p, 0.86f);                      // f_long[9]
    }

    /** was: WY.m_super(b,b,b,f) — trigger multiplier. */
    private float mult(boolean bl, boolean bl2, boolean bl3, float yawDelta) {
        float lo = bl3 ? 1.48f : (bl2 ? 1.34f : 1.38f);   // f_long[10..12]
        float hi = bl3 ? 2.2f
            : ((bl || yawDelta >= 9.0f) ? 2.2f : 2.04f);  // f_long[13..16]
        return rng.uniform(lo, hi) + rng.uniform(0.0f, JITTER_EPS);   // tiny jitter
    }
}
