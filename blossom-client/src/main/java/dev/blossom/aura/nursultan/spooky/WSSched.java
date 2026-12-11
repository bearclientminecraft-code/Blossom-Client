package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Scheduler/gate for the Wc pattern-memory sub-stage. Port of Nursultan {@code game.runtime.WS}.
 *
 * <p>Manages re-trigger conditions based on the shared tick counter and a 90 ms threshold, asks Wc
 * whether a stored rotation plan is due, validates the planned rotation with a multiplier-scan
 * fallback, returning Wk(rotation, yawSpeed, pitchSpeed, active).
 *
 * <p>TEMP-BY-COORD: the original {@code Wx} record port lives in {@link WxRecord}; the Wc pattern
 * memory itself has since been ported from its decompiled original into {@link WcPlanner} and is
 * delegated to below.
 */
// was: WS
final class WSSched {

    private static final long GATE_MS = 90L;               // was: f_protected[0],[1]
    private static final float INTENSITY_BASE = 0.38273627f;    // was: f_while[0]
    private static final float INTENSITY_GAIN = 0.7637284f;     // was: f_while[1]
    private static final float INTENSITY_BOOST = 0.32736284f;   // was: f_while[2]
    private static final int MIN_VALUE = Integer.MIN_VALUE;     // was: f_double[2]

    private final NursRng rng = new NursRng();
    private final WcPlanner wc = new WcPlanner();          // was: f_super[0]
    private int lastCounter = MIN_VALUE;                   // was: f_super[1]

    WSSched() {
        lastCounter = MIN_VALUE;
    }

    /** was: WS.m_super() — reset. */
    public void reset() {
        lastCounter = MIN_VALUE;
        wc.reset();
        rng.reset();
    }

    /**
     * was: WS.m_super(pa, ORn, cg from, cg mid, cg to, double gcd, boolean b8, boolean b9, boolean b10,
     * float yawSpeedIn, float pitchSpeedIn, boolean b13, float f3, boolean b15) (line 139).
     */
    public PipelineStageRecords.WkResult solve(SpookyContext ctx, NursTarget target, RotValue from,
                                               RotValue mid, RotValue to, double gcd, boolean b8,
                                               boolean b9, boolean b10, float yawSpeedIn, float pitchSpeedIn,
                                               boolean b13, float f3, boolean b15) {
        if (ctx == null || target == null || from == null || mid == null || to == null) {
            return PipelineStageRecords.WkResult.inactive(to, yawSpeedIn, pitchSpeedIn);
        }
        long now = System.currentTimeMillis();
        retrigger(ctx, from, mid, to, gcd, yawSpeedIn, pitchSpeedIn, b13, f3, b15, now);
        if (!wc.activeWindow(now)) {
            return PipelineStageRecords.WkResult.inactive(to, yawSpeedIn, pitchSpeedIn);
        }
        WxRecord wx = wc.plan(from, mid, to, gcd, b8, yawSpeedIn, pitchSpeedIn, now);
        if (!wx.active()) {
            return PipelineStageRecords.WkResult.inactive(to, yawSpeedIn, pitchSpeedIn);
        }
        RotValue out = fallback(ctx, target, to, wx.rotation(), wx.yawOffset(), wx.pitchOffset(), gcd, b9, b10);
        return new PipelineStageRecords.WkResult(out, wx.yawSpeed(), wx.pitchSpeed(), true);
    }

    /** was: WS.retrigger(...) (line 179). */
    private void retrigger(SpookyContext ctx, RotValue from, RotValue mid, RotValue to, double gcd,
                           float yawSpeedIn, float pitchSpeedIn, boolean bl, float f3, boolean bl2, long now) {
        int n = ctx.tickCounter();                                                          // was: pa.m_long()
        if (lastCounter == MIN_VALUE) {
            lastCounter = n;
            if (n <= 0 || ctx.timer().elapsed() <= GATE_MS) return;                         // pa.m_while().m_super() <= 90
        }
        if (n == lastCounter) return;                                                       // counter dedup
        lastCounter = n;
        if (ctx.timer().elapsed() > GATE_MS) return;
        float intensity = bl
            ? NursMath.clamp(INTENSITY_BASE + f3 * INTENSITY_GAIN + (bl2 ? INTENSITY_BOOST : 0.0f), 0.0f, 1.0f)
            : 0.0f;                                                                          // f_while[0..6]
        wc.feed(now, from, mid, to, gcd, yawSpeedIn, pitchSpeedIn, bl, intensity, bl2);
    }

    /** was: WS.fallback(pa, ORn, cg to, cg plan, float f, float f2, double gcd, boolean check, boolean skip) (line 110). */
    private RotValue fallback(SpookyContext ctx, NursTarget target, RotValue to, RotValue plan,
                              float f, float f2, double gcd, boolean check, boolean skip) {
        if (!check || skip || ctx.validity(target, plan)) return plan;
        float[] mults = {0.78372836f, 0.5273628f, 0.2927363f, 0.13726372f};                 // f_while[7..10]
        for (float m : mults) {
            RotValue cand = new RotValue(to.yaw + quant(f * m, gcd),
                NursMath.clamp(to.pitch + quant(f2 * m, gcd), -90.0f, 90.0f));              // f_while[11],[12]
            if (ctx.validity(target, cand)) return cand;
        }
        return to;   // NOTE: original returned cg2 (pre-plan rotation == "from"); WS receives "to" in this slot.
    }

    /** was: WS.quant(f, gcd) (line 164). */
    private float quant(float f, double gcd) {
        if (Math.abs(f) <= 1e-4f || gcd <= 1e-5) return f;
        int n = Math.round(f / (float) gcd);
        if (n == 0) n = f > 0.0f ? 1 : -1;
        return n * (float) gcd;
    }
}
