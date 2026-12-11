package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;

/**
 * Burst/jitter "special-case" engine: randomly arms timed burst episodes while aiming and, while
 * armed, emits a decaying gain envelope plus signed yaw/pitch offsets. Port of Nursultan
 * {@code game.runtime.pH}.
 *
 * <p>Original state slots ({@code pH.f_super Object[12]}):
 * [0]=next re-arm evaluation time, [1]=burst window start, [2]=burst window end,
 * [3]=intensity (gate threshold scale), [4]=primary yaw gain cap, [5]=primary pitch gain cap,
 * [6]=secondary yaw gain, [7]=secondary pitch gain, [8]=yaw offset amplitude (deg),
 * [9]=pitch offset amplitude (deg), [10]=jitter sub-flag, [11]=armed flag.
 *
 * <p>pi accessor mapping (bytecode-pinned by game.runtime/pi.java): m_interface()=yawError,
 * m_super()=pitchError, m_protected()=pullbackFlick, m_const()=detachedAim,
 * m_static()=currentHardRaycast. (shaper_subs.md §0's semantic labels are superseded by that mapping.)
 */
// was: pH
final class PHBurst {
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    /**
     * Burst result. Port of Nursultan {@code game.runtime.pw} (9-component record; accessor contract
     * pinned in shaper_subs.md §9): armed=m_protected, angularFlick=m_const, yawOffset=m_super,
     * pitchOffset=m_transient, yawGain=m_long, pitchGain=m_interface, gainA=m_double (secondary yaw),
     * gainB=m_static (secondary pitch), wobble=m_try (shared smoothing clamp multiplier).
     */
    record PwBurst(
        boolean armed,
        boolean angularFlick,
        float yawOffset,
        float pitchOffset,
        float yawGain,
        float pitchGain,
        float gainA,
        float gainB,
        float wobble
    ) {
        /** was: pw.m_while() — neutral factory (disarmed, all zeros). */
        static PwBurst neutral() {
            return new PwBurst(false, false, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        }
    }

    private final NursRng rng;

    private long nextEval;        // was: f_super[0]
    private long windowStart;     // was: f_super[1]
    private long windowEnd;       // was: f_super[2]
    private float intensity;      // was: f_super[3]
    private float yawCap;         // was: f_super[4]
    private float pitchCap;       // was: f_super[5]
    private float secYaw;         // was: f_super[6]
    private float secPitch;       // was: f_super[7]
    private float yawAmp;         // was: f_super[8]
    private float pitchAmp;       // was: f_super[9]
    private boolean jitter;       // was: f_super[10]
    private boolean armed;        // was: f_super[11]

    PHBurst(NursRng rng) {
        this.rng = rng;
        // was: pH ctor (+ m_while() init): slots 0-2 = 0, slots 8-11 = 0/false, slots 3-7 seeded:
        this.nextEval = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.intensity = 11.0f;    // was: f_while[0]
        this.yawCap = 1.0f;        // was: f_while[1]
        this.pitchCap = 1.0f;      // was: f_while[2]
        this.secYaw = 0.55f;       // was: f_while[3]
        this.secPitch = 0.42f;     // was: f_while[4]
        this.yawAmp = 0.0f;
        this.pitchAmp = 0.0f;
        this.jitter = false;
        this.armed = false;
    }

    /** was: pH.m_super() — reset (slot3 = U(8.5,14.5), slots 4-7 back to 1/1/0.55/0.42). */
    void reset() {
        this.nextEval = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.intensity = rng.uniform(8.5f, 14.5f);   // was: Wq.m_super(f_long[0], f_long[1])
        this.yawCap = 1.0f;
        this.pitchCap = 1.0f;
        this.secYaw = 0.55f;
        this.secPitch = 0.42f;
        this.yawAmp = 0.0f;
        this.pitchAmp = 0.0f;
        this.jitter = false;
        this.armed = false;
    }

    /**
     * was: pH.m_super(pi,b,b,b,long) — main entry; {@code elapsed} = WF-timer ms
     * (pN passes {@code pa.m_while().m_super()}).
     */
    PwBurst burst(PiPlan plan, boolean bl, boolean bl2, boolean bl3, long elapsed) {
        long now = System.currentTimeMillis();
        boolean armedOk = elapsed >= 500L && bl3;                       // was: l >= f_double[3] && bl3
        if (armedOk || !plan.pullbackFlick()) {                          // was: pi.m_protected()
            this.armed = false;                                          // f_try[17]=11
            this.jitter = false;                                         // f_try[18]=10
        }
        if (now >= windowEnd) {                                          // was: l2 >= f_super[f_try[19]=2]
            this.armed = false;
            this.jitter = false;
        }
        if (!armed && now >= nextEval && mayArm(plan, bl, bl2, bl3, elapsed)) {
            reArm(now, plan, bl, bl3);
        }
        if (!armed) {
            return PwBurst.neutral();                                    // was: pw.m_while()
        }
        float p = NursMath.clamp((now - windowStart)
            / (float) Math.max(1L, windowEnd - windowStart), 0.0f, 1.0f);   // burst progress
        float e = (float) Math.pow(Math.max(0.0f, 1.0f - p), 0.54);         // envelope decay
        float env = 0.16f + e * 0.96f;                                      // e(0)=1.12 → e(1)=0.16
        float fl = jitter ? Math.max(0.74f, (float) Math.sin((double) p * Math.PI)) : 0.0f;
        float yawGain = NursMath.clamp(env, 1.0f, yawCap);                  // → pw yawGain  ∈ [1, 2.42]
        float pitchGain = NursMath.clamp(env, 1.0f, pitchCap);              // → pw pitchGain ∈ [1, 1.52]
        float wobble = NursMath.clamp(env, 0.72f, 1.22f);                   // → pw wobble
        float yawOff = yawAmp * fl;                                         // ∈ [−5.4, 5.4] deg
        float pitchOff = pitchAmp * fl;                                     // ∈ [−1.75, 1.75] deg
        boolean flick = jitter && fl > 0.08f;
        return new PwBurst(true, flick, yawOff, pitchOff, yawGain, pitchGain, secYaw, secPitch, wobble);
    }

    /** was: pH.m_while(pi,b,b,b,long) — "may a burst arm now?" gate. */
    private boolean mayArm(PiPlan plan, boolean bl, boolean bl2, boolean bl3, long elapsed) {
        if (plan.pullbackFlick()) {                       // was: pi.m_protected()
            return false;
        }
        if (bl3 && elapsed >= 500L) {                     // was: bl3 && l >= f_double[5]
            return false;
        }
        if (bl2) {                                        // 18..98 ms micro-window branch
            boolean inWin = elapsed > 18L && elapsed <= 98L;   // was: f_double[6]/f_double[7]
            if (!inWin) {
                return false;
            }
            if (plan.yawError() >= 2.2f) {                // was: f_while[24]
                return rng.bernoulli(0.38f);              // was: f_long[4]
            }
            if (plan.pitchError() >= 1.1f) {              // was: f_while[25]
                return rng.bernoulli(0.38f);
            }
            if (plan.currentHardRaycast()) {              // was: pi.m_static()
                return false;
            }
            return rng.bernoulli(0.38f);
        }
        if (plan.detachedAim() && elapsed >= 32L) {       // was: pi.m_const() && l >= f_double[8]
            return rng.bernoulli(0.24f);                  // was: f_long[5]
        }
        if (plan.currentHardRaycast()
            && plan.yawError() < intensity
            && plan.pitchError() < 3.2f) {                // was: f_while[26]
            if (plan.yawError() > 4.8f) {                 // was: f_while[27]
                return false;
            }
            if (elapsed < 70L) {                          // was: f_double[9]
                return false;
            }
            return rng.bernoulli(0.18f);                  // was: f_long[6]
        }
        float thr = plan.currentHardRaycast()
            ? intensity * 0.86f                           // was: f_while[28]
            : Math.max(4.4f, intensity * 0.58f);          // was: f_while[29]/f_while[30]
        boolean a = plan.yawError() >= thr;
        boolean b = plan.currentHardRaycast() && plan.yawError() >= 4.8f;   // was: f_while[31]
        boolean c = bl3 && bl
            && (plan.yawError() >= 3.4f || plan.pitchError() >= 1.8f);      // was: f_while[32]/[33]
        return a || b || c;
    }

    /** was: pH.m_super(long,pi,b,b) — re-arm a burst window. */
    private void reArm(long now, PiPlan plan, boolean bl, boolean bl3) {
        float yawDelta = plan.yawError();
        boolean aggr = plan.detachedAim()                 // was: pi.m_const()
            || yawDelta >= 14.0f                          // was: f_while[34]
            || (plan.currentHardRaycast() && yawDelta >= 8.0f);   // was: pi.m_static(), f_while[35]
        this.yawCap = rng.uniform(aggr ? 1.48f : 1.24f, aggr ? 2.36f : 1.82f);      // f_long[7..10]
        this.pitchCap = rng.uniform(bl3 && bl ? 1.12f : 1.02f, aggr ? 1.46f : 1.28f); // f_long[11..14]
        this.secYaw = rng.uniform(aggr ? 0.52f : 0.38f, aggr ? 0.86f : 0.68f);      // f_long[15..18]
        this.secPitch = rng.uniform(0.24f, aggr ? 0.52f : 0.42f);                   // f_long[19..21]
        boolean jit = (plan.detachedAim() && yawDelta <= 12.0f)                     // f_while[36]
            || (plan.currentHardRaycast() && yawDelta <= 5.6f)                      // f_while[37]
            || rng.bernoulli(0.18f);                                                // f_long[22]
        this.jitter = jit;
        if (jit) {
            float sign = rng.coin() ? 1.0f : -1.0f;        // was: Math.random() > 0.5 ? f_while[38] : f_while[39]
            this.yawAmp = sign * rng.uniform(aggr ? 2.2f : 1.25f, aggr ? 5.4f : 3.6f);    // f_long[24..27]
            this.pitchAmp = rng.uniform(aggr ? -1.75f : -0.95f, aggr ? 1.75f : 0.95f);    // f_long[28..31]
            this.yawCap = Math.max(yawCap, rng.uniform(1.74f, 2.42f));    // f_long[32]/[33]
            this.pitchCap = Math.max(pitchCap, rng.uniform(1.18f, 1.52f)); // f_long[34]/[35]
            this.secYaw = Math.max(secYaw, rng.uniform(0.62f, 0.9f));     // f_long[36]/[37]
            this.secPitch = Math.max(secPitch, rng.uniform(0.34f, 0.58f)); // f_long[38]/[39]
        } else {
            this.yawAmp = 1.0f;    // was: f_while[40]
            this.pitchAmp = 0.0f;  // was: f_while[41]
        }
        this.windowStart = now;
        this.windowEnd = now + (long) rng.uniform(jit ? 120.0f : 72.0f,
            jit ? 230.0f : (aggr ? 150.0f : 126.0f));     // f_long[40..44]
        this.nextEval = now + (long) rng.uniform(jit ? 260.0f : 340.0f,
            jit ? 760.0f : (aggr ? 880.0f : 1120.0f));    // f_long[45..49]
        this.intensity = rng.uniform(4.8f, jit ? 12.5f : 9.8f);   // f_long[50..52]
        this.armed = true;
    }
}
