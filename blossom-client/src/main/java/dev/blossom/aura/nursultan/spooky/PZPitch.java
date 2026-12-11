package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Final pitch-axis speed shaper: proximity damping in small-miss mode, timed suppress/boost windows
 * driven by its own re-arm scheduler, and a random gain; returns (pitchSpeed', factor∈[0,1]).
 * When {@code plan.holdPitch()} (was: pi.m_long(), the freeze-pitch flag) → neutral (floor, 0).
 * Port of Nursultan {@code game.runtime.pz}.
 *
 * <p>Original state slots ({@code pz.f_super Object[4]}):
 * [0]=next re-arm time, [1]=suppress-until, [2]=boost-until, [3]=random gain.
 *
 * <p>pi accessor mapping: m_interface()=yawError (unused here), m_super()=pitchError,
 * m_long()=holdPitch, m_static()=currentHardRaycast, m_const()=detachedAim, m_protected()=pullbackFlick.
 */
// was: pz
final class PZPitch {
    /** Result record. Port of Nursultan {@code game.runtime.WO}: m_while()=speed, m_super()=factor. */
    record WoResult(float speed, float factor) {}

    private final NursRng rng;

    private long nextReArm;       // was: f_super[0]
    private long suppressUntil;   // was: f_super[1]
    private long boostUntil;      // was: f_super[2]
    private float gain;           // was: f_super[3]

    PZPitch(NursRng rng) {
        this.rng = rng;
        // was: pz ctor (+ m_double() init): slots 0-2 = 0, slot3 = f_double[0] = 1.0
        this.nextReArm = 0L;
        this.suppressUntil = 0L;
        this.boostUntil = 0L;
        this.gain = 1.0f;
    }

    /** was: pz.m_super() — reset. */
    void reset() {
        this.nextReArm = 0L;
        this.suppressUntil = 0L;
        this.boostUntil = 0L;
        this.gain = 1.0f;        // was: f_double[1]
    }

    /** was: pz.m_super(pi,f,f,f,b) — main entry. pN call: (plan, pitchSpeed, pitchMult, frame, var23_17). */
    WoResult shape(PiPlan plan, float speed, float factor, float floor, boolean bl) {
        if (plan.holdPitch()) {
            return new WoResult(floor, 0.0f);          // was: new WO(f3, f_double[2]) — pitch frozen
        }
        long l = System.currentTimeMillis();
        schedule(l, plan, bl);
        float s = speed;
        float f = factor;
        if (plan.currentHardRaycast() && !plan.detachedAim() && !plan.pullbackFlick()) {
            // proximity damping
            float k = NursMath.clamp(plan.pitchError() / 2.8f, 0.16f, 0.72f);   // f_double[3..5]
            s = Math.min(s, Math.max(floor, plan.pitchError() * k + floor * 0.65f));   // f_double[6]
            f *= NursMath.clamp(k, 0.18f, 0.58f);                               // f_double[7]/[8]
        }
        if (l < suppressUntil && !plan.pullbackFlick()) {
            s = Math.min(s, floor * rng.uniform(0.7f, 1.35f));   // f_transient[0]/[1]
            f *= 0.18f;                                          // f_double[9]
        }
        if (l < boostUntil || plan.pullbackFlick()) {
            float k = plan.pullbackFlick()
                ? rng.uniform(0.72f, 0.92f)                      // f_transient[2]/[3]
                : rng.uniform(0.42f, 0.66f);                     // f_transient[4]/[5]
            s = Math.max(s, plan.pitchError() * k);
            f = Math.max(f, plan.pullbackFlick()
                ? rng.uniform(0.72f, 0.94f)                      // f_transient[6]/[7]
                : rng.uniform(0.48f, 0.72f));                    // f_transient[8]/[9]
        }
        return new WoResult(Math.max(floor, s * gain), NursMath.clamp(f, 0.0f, 1.0f));   // f_double[10]/[11]
    }

    /** was: pz.m_super(long,pi,b) — suppress/boost scheduler. */
    private void schedule(long l, PiPlan plan, boolean bl) {
        if (l < nextReArm) {
            return;
        }
        this.gain = rng.uniform(0.74f, bl ? 1.28f : 1.08f);      // f_transient[10..12]
        if (!plan.pullbackFlick() && plan.pitchError() < 3.0f    // f_double[12]
            && rng.bernoulli(plan.currentHardRaycast() ? 0.46f : 0.24f)) {   // f_transient[13]/[14]
            this.suppressUntil = l + (long) rng.uniform(45.0f, 115.0f);      // f_transient[15]/[16]
        }
        if ((plan.detachedAim() || plan.pitchError() > 2.4f)     // f_double[13]
            && rng.bernoulli(bl ? 0.42f : 0.2f)) {               // f_transient[17]/[18]
            this.boostUntil = l + (long) rng.uniform(55.0f, 125.0f);         // f_transient[19]/[20]
        }
        this.nextReArm = l + (long) rng.uniform(bl ? 70.0f : 115.0f, bl ? 180.0f : 310.0f);  // f_transient[21..24]
    }
}
