package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Proximity/re-trigger module: watches the combined angular error; when the error grows ≥24 % past
 * the last recorded value it records a trigger, arms a short randomized multiplier (≈1.72–2.32)
 * valid for 42–86 ms and returns (active, ramp, multiplier) while armed.
 * Port of Nursultan {@code game.runtime.ph}.
 *
 * <p>Original state slots ({@code ph.f_super Object[8]}):
 * [0]=trigger-record time, [1]=next arm-check time, [2]=armed expiry, [3]=shadow deadline
 * (written, never read — vestigial), [4]=last recorded angular error, [5]=armed multiplier,
 * [6]=trigger-recorded flag, [7]=armed flag.
 *
 * <p>pi accessor mapping: m_interface()=yawError, m_super()=pitchError, m_const()=detachedAim,
 * m_protected()=pullbackFlick, m_static()=currentHardRaycast.
 */
// was: ph
final class PHSlow {
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    /**
     * Result record. Port of Nursultan {@code game.runtime.pt}:
     * m_super()=active, m_static()=ramp → {@code factorA}, m_while()=multiplier → {@code factorB}.
     */
    record PtResult(boolean active, float factorA, float factorB) {
        /** was: pt.m_try() — neutral factory. */
        static PtResult neutral() {
            return new PtResult(false, 0.0f, 0.0f);
        }
    }

    private final NursRng rng;

    private long recordTime;       // was: f_super[0]
    private long nextCheck;        // was: f_super[1]
    private long expiry;           // was: f_super[2]
    private long shadowDeadline;   // was: f_super[3] (vestigial — never read in the original)
    private float lastError;       // was: f_super[4]
    private float multiplier;      // was: f_super[5]
    private boolean recorded;      // was: f_super[6]
    private boolean armed;         // was: f_super[7]

    PHSlow(NursRng rng) {
        this.rng = rng;
        // was: ph ctor (+ m_while() init): slots 0-4/6-7 zero/false, slot5 = f_try[0] = 1.0
        this.recordTime = 0L;
        this.nextCheck = 0L;
        this.expiry = 0L;
        this.shadowDeadline = 0L;
        this.lastError = 0.0f;
        this.multiplier = 1.0f;
        this.recorded = false;
        this.armed = false;
    }

    /** was: ph.m_super() — full reset. */
    void reset() {
        this.recordTime = 0L;
        this.nextCheck = 0L;
        this.expiry = 0L;
        this.shadowDeadline = 0L;
        this.lastError = 0.0f;
        this.multiplier = 1.0f;
        this.recorded = false;
        this.armed = false;
    }

    /** was: ph.m_long() — reset-on-fail (slots 0, 4, 6, 7 only). */
    private void failReset() {
        this.recordTime = 0L;
        this.lastError = 0.0f;
        this.recorded = false;
        this.armed = false;
    }

    /** was: ph.m_super(pi) — combined angular error sqrt(yawΔ² + pitchΔ²·2.15) (OOCJ.m_static ⇒ sqrt). */
    private float combinedError(PiPlan plan) {
        float y = plan.yawError();
        float p = plan.pitchError();
        return (float) Math.sqrt((double) (y * y + p * p * 2.15f));
    }

    /** was: ph.m_super(double) — micro-rounding round(d·1e6)/1e6. */
    private float round6(double d) {
        return (float) (Math.round(d * 1.0E6) / 1.0E6);
    }

    /** was: ph.m_super(pi,float,b) — main entry. */
    PtResult proximity(PiPlan plan, float floor, boolean bl) {
        long now = System.currentTimeMillis();
        float err = combinedError(plan);
        boolean proceed = !(bl || plan.currentHardRaycast())   // was: pi.m_static() forces neutral
            && err > floor * 4.0f;                             // was: f_try[3]; m_const/m_protected land here too
        if (!proceed) {
            failReset();
            return PtResult.neutral();                          // was: pt.m_try()
        }
        if (!(recorded && !(err > lastError * 1.24f))) {        // was: f_try[4]
            record(now, err);
        }
        float ramp = 1.0f - NursMath.clamp(err / Math.max(floor, lastError), 0.0f, 1.0f);
        if (!armed && now >= nextCheck && ramp > rng.uniform(0.52f, 0.64f)) {   // f_long[0]/[1]
            arm(now);
        }
        if (now >= expiry) {
            return PtResult.neutral();
        }
        float prog = NursMath.clamp((now - recordTime)
            / (float) Math.max(1L, expiry - recordTime), 0.0f, 1.0f);
        float env = 0.32f + (float) Math.pow(1.0f - prog, 0.36) * 0.68f;   // 1.0 → 0.32
        return new PtResult(true, env, multiplier);
    }

    /** was: ph.m_super(long,float) — record a trigger. */
    private void record(long now, float err) {
        this.recordTime = now;
        this.lastError = Math.max(0.001f, err);   // was: f_try[13]
        this.recorded = true;
        this.armed = false;
    }

    /** was: ph.m_super(long) — arm the multiplier. */
    private void arm(long now) {
        this.multiplier = round6(rng.uniform(1.7234382842983, 2.320309329));   // f_long[3]/[4]
        this.nextCheck = now;
        this.expiry = now + (long) rng.uniform(42.0f, 86.0f);                  // f_long[5]/[6]
        this.shadowDeadline = now + (long) rng.uniform(260.0f, 620.0f);        // f_long[7]/[8] (vestigial)
        this.armed = true;
    }
}
