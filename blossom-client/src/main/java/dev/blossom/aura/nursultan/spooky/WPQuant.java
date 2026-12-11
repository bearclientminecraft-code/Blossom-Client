package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Yaw step quantizer + burst amplifier: during a burst window amplifies the proposed yaw step
 * proportionally to the remaining yaw error with a decaying gain, adds an overshoot nudge on huge
 * error, then quantizes into whole steps of {@code floor} degrees with ±1-step anti-repetition.
 * Port of Nursultan {@code game.runtime.WP}.
 *
 * <p>Original state slots ({@code WP.f_super Object[8]}):
 * [0]=next gate-check time, [1]=burst window start, [2]=burst window end,
 * [3]=burst gain amplitude, [4]=burst yawΔ gain, [5]=last effective turn,
 * [6]=last rounded step count, [7]=repeat counter.
 *
 * <p>pi accessor mapping: m_interface()=yawError, m_protected()=pullbackFlick, m_const()=detachedAim,
 * m_static()=currentHardRaycast, m_transient()=rotation (target yaw for the nudge direction).
 */
// was: WP
final class WPQuant {
    /** Result record. Port of Nursultan {@code game.runtime.Wm}: m_super()=turn, m_while()=flag. */
    record WmResult(float turn, boolean flag) {}

    private final NursRng rng;

    private long nextGate;       // was: f_super[0]
    private long windowStart;    // was: f_super[1]
    private long windowEnd;      // was: f_super[2]
    private float burstAmp;      // was: f_super[3]
    private float deltaGain;     // was: f_super[4]
    private float lastTurn;      // was: f_super[5]
    private int lastStep;        // was: f_super[6]
    private int repeat;          // was: f_super[7]

    WPQuant(NursRng rng) {
        this.rng = rng;
        // was: WP ctor (+ m_double() init): slots 0-2=0, slots 5-7=0, slot3 = f_double[0] = 1.0, slot4 = f_double[1] = 0.0
        this.nextGate = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.burstAmp = 1.0f;
        this.deltaGain = 0.0f;
        this.lastTurn = 0.0f;
        this.lastStep = 0;
        this.repeat = 0;
    }

    /** was: WP.m_super() — reset. */
    void reset() {
        this.nextGate = 0L;
        this.windowStart = 0L;
        this.windowEnd = 0L;
        this.burstAmp = 1.0f;    // was: f_double[2]
        this.deltaGain = 0.0f;   // was: f_double[3]
        this.lastTurn = 0.0f;    // was: f_double[4]
        this.lastStep = 0;
        this.repeat = 0;
    }

    /**
     * was: WP.m_super(pa,cg,pi,f,f,b,b,b) — main entry.
     * pN call: (pa, cg, pi, WY.step, frame, v9, v10, var6_6).
     */
    WmResult quantize(SpookyContext ctx, RotValue rot, PiPlan plan, float yawStep, float floor,
                      boolean v6, boolean v7, boolean v8) {
        long now = System.currentTimeMillis();
        float yawDelta = plan.yawError();                                  // was: pi.m_interface()
        int steps0 = Math.max(1, Math.round(yawStep / floor));             // was: f_while[2] = 1
        this.repeat = steps0 == lastStep ? repeat + 1 : 0;                 // was: f_static[10..13]
        boolean burst = now < windowEnd;
        if (!burst && now >= nextGate && gate(ctx, plan, yawDelta, v6, v7, v8)) {
            reArm(now, plan, yawDelta, v8);
            burst = true;
        }
        float turn = yawStep;
        boolean flag = false;
        if (burst) {
            float p = NursMath.clamp((now - windowStart)
                / (float) Math.max(1L, windowEnd - windowStart), 0.0f, 1.0f);
            float gain = 0.34f + (float) Math.pow(1.0f - p, 0.42) * burstAmp;   // f_double[7]/[8], f_try[0]
            turn = Math.max(turn, yawDelta * deltaGain * gain);
            // NOTE: bounds invert when lastTurn < ~0.45° — NursRng.uniform then returns the low
            // bound 1.08 (Wq semantics unresolved; see shaper_subs.md §10.1).
            turn *= rng.uniform(1.08f, 1.0f + lastTurn * 0.18f);            // f_try[1], f_double[9]/[10]
            flag = true;
        }
        if (repeat >= 1 && yawDelta > floor * 4.0f) {                       // was: f_while[10]=1, f_double[11]
            // was: Wo.m_super(rotYaw, planTransientYaw) = wrapDegrees(target − current), signum → ±1
            float dir = Math.signum(RotUtil.yawDelta(rot.yaw, plan.rotation().yaw));
            float nudge = dir == 0.0f
                ? rng.uniform(-2.0f, 2.0f)                                  // f_try[2]/[3]
                : dir * rng.uniform(1.0f, v6 ? 6.0f : 3.0f);                // f_try[4..6]
            turn = Math.max(floor, turn + nudge * floor);
            flag |= v6 || repeat >= 2;                                      // f_transient[0] = 2
        }
        int steps = Math.max(1, Math.round(turn / floor));                  // was: f_while[13] = 1
        if (steps == lastStep && steps > 1) {
            steps += rng.coin() ? 1 : -1;   // was: Math.random() > f_try[7] ? f_while[15] : f_transient[1](byte −1)
        }
        turn = Math.max(floor, steps * floor);
        this.lastStep = steps;
        this.lastTurn = turn;
        return new WmResult(turn, flag);
    }

    /** was: WP.m_super(pa,pi,f,b,b,b) — burst gate. */
    private boolean gate(SpookyContext ctx, PiPlan plan, float yawDelta,
                         boolean bl, boolean bl2, boolean bl3) {
        if (bl2) {                                                          // "special engaged" suppresses
            return false;
        }
        if (yawDelta <= 1.65f) {                                            // f_double[13]
            return false;
        }
        if (ctx.timer().elapsed() < 42L) {                                  // was: pa.m_while().m_super() < f_long[4]
            return false;
        }
        if (plan.pullbackFlick()) {                                         // was: pi.m_protected()
            return true;
        }
        if (plan.detachedAim()) {                                           // was: pi.m_const()
            return true;
        }
        if (!plan.currentHardRaycast() && yawDelta > 3.4f) {                // f_double[14]
            return true;
        }
        if (bl3 && yawDelta > 2.4f) {                                       // f_double[15]
            return true;
        }
        if (bl && yawDelta > 5.0f) {                                        // f_double[16]
            return rng.bernoulli(0.64f);                                    // f_try[8]
        }
        return (repeat >= 2 && yawDelta > 10.0f)                            // f_transient[2]=2, f_double[17]
            || (yawDelta > 12.0f && rng.bernoulli(0.34f));                  // f_double[18], f_try[9]
    }

    /** was: WP.m_super(long,pi,f,b) — re-arm the burst window. */
    private void reArm(long now, PiPlan plan, float yawDelta, boolean bl) {
        boolean hi = plan.detachedAim() || plan.pullbackFlick() || !plan.currentHardRaycast()
            || yawDelta > 12.0f;                                            // f_double[19]
        this.burstAmp = rng.uniform(hi ? 1.34f : 1.08f, hi ? 2.18f : 1.62f);        // f_try[10..13]
        this.deltaGain = rng.uniform(hi ? 0.46f : 0.3f,
            bl ? 0.82f : (hi ? 0.74f : 0.58f));                                 // f_try[14..16], f_double[20]/[21]
        this.nextGate = now;
        this.windowStart = now + (long) rng.uniform(hi ? 58.0f : 46.0f, hi ? 128.0f : 96.0f);  // f_try[17..20]
        this.windowEnd = now + (long) rng.uniform(hi ? 120.0f : 185.0f, hi ? 420.0f : 680.0f); // f_try[21..24]
    }
}
