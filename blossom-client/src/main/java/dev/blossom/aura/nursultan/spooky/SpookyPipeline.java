package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Main Spooky rotation pipeline. Port of Nursultan {@code game.runtime.Wv}.
 *
 * <p>Wiring (all stage calls and boolean flag slots are pinned 1:1 from the decompiled source):
 * <ol>
 *   <li>pre-processor pF (13-arg call, output rebinds to/target + speeds + flags);</li>
 *   <li>pQ flagD → near/full private path (catch-up burst U(2.27362837, 4.83737733));</li>
 *   <li>early fast path: !f11 && !f12 && !f9 && !f8 && !f7 and |yawDiff| ≤ max(g·18, 2.2),
 *       |pitch| ≤ max(g·12, 1.1);</li>
 *   <li>full path: retimer (k = 0.35·f7 + 0.45·f8 + 0.55·f9; yaw amplitude 0.46+0.42k / 0.58+0.68k,
 *       pitch 0.18+0.16k, speed mult 0.97±0.02k, refresh f9?88:130..f8?220:380 ms), scheduled offsets
 *       (near2 gate g·3.5 / g·2.0, injection 0.34/0.18 when f8), stuck detection (slots 16/17/18,
 *       recovery after 6 ticks with pitch step·0.55), then the module chain
 *       WV → WK → (pitch refreeze) → WG → WS → Wd → pl → Wg → WR.</li>
 * </ol>
 */
// was: Wv
public final class SpookyPipeline {

    private static final double MIN_GCD = 0.035;          // was: f_double[0],[1]
    private static final float DEAD = 1e-4f;              // was: f_try[54],[60],[67]
    private static final int MIN_VALUE = Integer.MIN_VALUE;

    private final NursRng rng = new NursRng();            // Wq static uniforms (catch-up burst etc.)

    private final WpPre wp = new WpPre();                 // was: f_super[0]
    private final WVDodge wv = new WVDodge();             // was: f_super[1]
    private final WKDodger wk = new WKDodger();           // was: f_super[2]
    private final WGDodger wg = new WGDodger();           // was: f_super[3]
    private final WgMicro wgMicro = new WgMicro();        // was: f_super[4]
    private final WsSpeed ws = new WsSpeed();             // was: f_super[5]
    private final WBCorridor wb = new WBCorridor();       // was: f_super[6]
    private final PFDispatcher pf = new PFDispatcher();   // was: f_super[7]
    private final WSSched wss = new WSSched();            // was: f_super[8]
    private final WdPlanner wd = new WdPlanner();         // was: f_super[9]
    private final PlWobble pl = new PlWobble();           // was: f_super[10]
    private final WRHash wr = new WRHash();               // was: f_super[11]

    private long retimeGate = 0L;      // was: f_super[12] (Long)
    private float yawOffset;           // was: f_super[13] (retimer yaw amplitude)
    private float pitchOffset;         // was: f_super[14] (retimer pitch amplitude)
    private float speedMult = 1.0f;    // was: f_super[15] (retimer speed mult — written, never read in Wv)
    private int stuckYawClass;         // was: f_super[16]
    private int stuckPitchClass;       // was: f_super[17]
    private int stuckCounter;          // was: f_super[18]

    private final SpookyContext ctx;
    private final GameAccess game;

    public SpookyPipeline(SpookyContext ctx, GameAccess game) {
        this.ctx = ctx;
        this.game = game;
    }

    /** was: Wv.m_super() — reset every stage and the retimer state. */
    public void reset() {
        retimeGate = 0L;                 // was: f_long[0]
        yawOffset = 0.0f;                // was: f_try[1]
        pitchOffset = 0.0f;              // was: f_try[2]
        speedMult = 1.0f;                // was: f_try[3]
        stuckYawClass = 0;               // was: f_while[0] (false→0)
        stuckPitchClass = 0;             // was: f_while[1]
        stuckCounter = 0;                // was: f_while[2]
        wp.reset();
        wv.reset();
        wk.reset();
        wg.reset();
        wgMicro.reset();
        ws.reset();
        wb.reset();
        pf.reset();
        wss.reset();
        wd.reset();
        pl.reset();
        wr.reset();
        rng.reset();
    }

    /** was: Wv.m_super() → pF.m_while() — "is the gate currently demanding correction". */
    public boolean active() {
        return pf.gateDemanding();
    }

    /**
     * was: Wv.m_super(pa, ORn, cg cur, cg targetRot, float maxYaw, float maxPitch, boolean f7..f12)
     * (line 558) — the main solve.
     */
    public FinalResult solve(NursTarget target, RotValue cur, RotValue targetRot, float maxYaw,
                             float maxPitch, boolean f7, boolean f8, boolean f9, boolean f10,
                             boolean f11, boolean f12) {
        double gcdRaw = gcdRaw();                        // was: Wo.m_super()
        float g = (float) Math.max(gcdRaw, MIN_GCD);
        long now = System.currentTimeMillis();
        // --- pre-processor (13-arg pF call) ---
        PipelineStageRecords.PQResult pq = pf.solve(ctx, target, cur, targetRot, maxYaw, maxPitch,
            gcdRaw, f10, f11, f12, f9, f8, f7);
        targetRot = pq.rotation();
        maxYaw = pq.yawSpeed();
        maxPitch = pq.pitchSpeed();
        f10 = pq.flagA();
        f12 = pq.flagB();
        f9 = pq.flagC();
        if (pq.flagD()) {
            // was: near/full private path (pD early exit accepted)
            return nearFullPath(target, cur, targetRot, maxYaw, maxPitch, gcdRaw,
                f11, f12, f9, f8, pq.suspicion(), pq.flagE());
        }
        float yawDiff = RotUtil.yawDelta(cur.yaw, targetRot.yaw);
        float pitchDiff = targetRot.pitch - cur.pitch;
        float pitchTarget = f10 ? 0.0f : pitchDiff;                     // was: f_try[4] / pitchDiff
        float yawRemaining = NursMath.clamp(yawDiff, -maxYaw, maxYaw);
        float pitchRemaining = f10 ? 0.0f : NursMath.clamp(pitchTarget, -maxPitch, maxPitch);
        // --- early fast path gate ---
        boolean early = f11 && !f12 && !f9 && !f8 && !f7
            && Math.abs(yawDiff) <= Math.max(g * 18.0f, 2.2f)           // f_try[6],[7]
            && Math.abs(pitchTarget) <= Math.max(g * 12.0f, 1.1f);      // f_try[8],[9]
        if (early) {
            return earlyPath(target, cur, targetRot, maxYaw, maxPitch, gcdRaw, g,
                yawDiff, pitchDiff, pitchTarget, yawRemaining, pitchRemaining, f10, f8, f11, f12, f9, pq);
        }
        // --- full path ---
        retimer(now, g, f7, f8, f9);
        boolean near2 = f11 && Math.abs(yawDiff) <= g * 3.5f && Math.abs(pitchTarget) <= g * 2.0f;   // f_try[14],[15]
        if (!near2) {
            yawRemaining += yawOffset;
            if (!f10) pitchRemaining += pitchOffset;
        } else if (f8) {
            yawRemaining += yawOffset * 0.34f;                          // f_try[16]
            if (!f10) pitchRemaining += pitchOffset * 0.18f;            // f_try[17]
        }
        // Wp GCD primitive
        PipelineStageRecords.WpResult wpR = wp.solve(yawDiff, pitchTarget, yawRemaining, pitchRemaining,
            gcdRaw, f10, f9, true);                                     // f_while[22]=true
        float yawDelta = wpR.yawDelta();
        float pitchDelta = f10 ? 0.0f : wpR.pitchDelta();               // f_try[18]
        // Ws speed modulator
        PipelineStageRecords.WfResult wsR = ws.solve(yawDiff, pitchTarget, yawDelta, pitchDelta, g,
            f10, f9, f8, f11, f12);
        yawDelta = wsR.yawSpeed();
        pitchDelta = f10 ? 0.0f : wsR.pitchSpeed();                     // f_try[19]
        // WB corridor/probe
        PipelineStageRecords.WBResult wbR = wb.solve(ctx, target, cur, yawDiff, pitchDiff,
            yawDelta, pitchDelta, maxYaw, maxPitch, gcdRaw, f10, f9, f8, f11, f12);
        yawDelta = wbR.yawDelta();
        pitchDelta = wbR.pitchDelta();
        f10 = wbR.flag();
        // (the divided WB speeds f_static/max(g,f5) are dead in the original — not carried)
        float qy = quantClass(yawDelta, g);
        float qp = quantClass(pitchDelta, g);
        // --- stuck detection (slots 16/17/18) ---
        if (qy == stuckYawClass && qp == stuckPitchClass && (qy != 0 || qp != 0)) {
            stuckCounter += 1;
        } else {
            stuckCounter = 0;
        }
        if (stuckCounter >= 6 && !f11) {                                // f_static[0]=6
            yawDelta = perturbClamp(yawDelta, yawDiff, g, f9);          // was: 4-arg (f, f2, f3, bl)
            if (!f10) pitchDelta = perturbClamp(pitchDelta, pitchTarget, g * 0.55f, true);   // f_try[20]
            yawDelta = quant4(yawDelta, gcdRaw, true, true);            // f_while[26],[27]
            pitchDelta = f10 ? 0.0f : quant4(pitchDelta, gcdRaw, false, true);   // f_while[28],[29]
            qy = quantClass(yawDelta, g);
            qp = quantClass(pitchDelta, g);
        }
        RotValue out = new RotValue(cur.yaw + yawDelta,
            NursMath.clamp(cur.pitch + pitchDelta, -90.0f, 90.0f));     // f_try[22],[23]
        out = candidateRecovery(target, cur, targetRot, out, f11, f12, gcdRaw,
            Math.abs(yawDelta), Math.abs(pitchDelta), near2);
        // --- module chain ---
        out = wv.solve(ctx, target, cur, targetRot, out, gcdRaw, f10, f11, f12);
        out = wk.solve(ctx, target, cur, targetRot, out, gcdRaw, f11, f12);
        if (f10 && out.pitch != cur.pitch) {
            out = new RotValue(out.yaw, cur.pitch);                     // pitch refreeze
        }
        out = wg.solve(ctx, target, cur, targetRot, out, gcdRaw, f10, f11, f12, f9, f8);
        boolean v2 = pq.boxHit() || pq.prHit();                         // was: pQ.m_interface() || pQ.m_super()
        PipelineStageRecords.WkResult wkS = wss.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f10, f11, f12, maxYaw, maxPitch, v2, pq.suspicion(), pq.flagE());
        out = wkS.rotation();
        PipelineStageRecords.WIResult wi = wd.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f10, f11, f12, wkS.yawSpeed(), wkS.pitchSpeed(), v2, f8, pq.prHit());
        out = wi.rotation();
        PipelineStageRecords.PAOut pa2 = pl.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f11, f12, v2, pq.flagE(), f9, f8, wi.yawSpeed(), wi.pitchSpeed());
        out = pa2.rotation();
        f10 = f10 && !v2 && !pq.flagE();
        stuckYawClass = quantClass(RotUtil.yawDelta(cur.yaw, out.yaw), g);
        stuckPitchClass = quantClass(out.pitch - cur.pitch, g);
        float speedYaw = quantCeil(Math.max(Math.abs(RotUtil.yawDelta(cur.yaw, out.yaw)), pa2.yawSpeed()), gcdRaw, true);
        float speedPitch = quantCeil(Math.max(Math.abs(out.pitch - cur.pitch), pa2.pitchSpeed()), gcdRaw, false);
        // Wg micro-correction
        PipelineStageRecords.WaOut wa = wgMicro.solve(ctx, target, cur, out, gcdRaw,
            f10, f11, f12, f9, f8, speedYaw, speedPitch);
        // WR final dodge
        return wrPath(target, cur, targetRot, wa.rotation(), gcdRaw, f10, f11, f12, f9, f8,
            wa.yawSpeed(), wa.pitchSpeed());
    }

    /** was: Wv early-path body (block20, lines 591-640). */
    private FinalResult earlyPath(NursTarget target, RotValue cur, RotValue targetRot, float maxYaw,
                                  float maxPitch, double gcdRaw, float g, float yawDiff, float pitchDiff,
                                  float pitchTarget, float yawRemaining, float pitchRemaining,
                                  boolean f10, boolean f8, boolean f11, boolean f12, boolean f9,
                                  PipelineStageRecords.PQResult pq) {
        PipelineStageRecords.WpResult wpR = wp.solve(yawDiff, pitchTarget, yawRemaining, pitchRemaining,
            gcdRaw, f10, false, true);                                  // f_while[5]=false, f_while[6]=true
        float yawDelta = wpR.yawDelta();
        float pitchDelta = f10 ? 0.0f : wpR.pitchDelta();               // f_try[10]
        PipelineStageRecords.WfResult wsR = ws.solve(yawDiff, pitchTarget, yawDelta, pitchDelta, g,
            f10, true, f8, f11, f12);               // f_while[7]=true
        yawDelta = wsR.yawSpeed();
        pitchDelta = f10 ? 0.0f : wsR.pitchSpeed();                     // f_try[11]
        PipelineStageRecords.WBResult wbR = wb.solve(ctx, target, cur, yawDiff, pitchDiff,
            yawDelta, pitchDelta, maxYaw, maxPitch, gcdRaw, f10, false, f8, f11, f12);   // f_while[8]=false
        yawDelta = wbR.yawDelta();
        pitchDelta = wbR.pitchDelta();
        f10 = wbR.flag();
        RotValue out = new RotValue(cur.yaw + yawDelta,
            NursMath.clamp(cur.pitch + pitchDelta, -90.0f, 90.0f));
        out = wv.solve(ctx, target, cur, targetRot, out, gcdRaw, f10, f11, f12);
        out = wk.solve(ctx, target, cur, targetRot, out, gcdRaw, f11, f12);
        if (f10 && out.pitch != cur.pitch) {
            out = new RotValue(out.yaw, cur.pitch);
        }
        out = wg.solve(ctx, target, cur, targetRot, out, gcdRaw, f10, f11, f12, true, f8);   // f_while[9]=true
        boolean v2 = pq.boxHit() || pq.prHit();
        PipelineStageRecords.WkResult wkS = wss.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f10, f11, f12, maxYaw, maxPitch, v2, pq.suspicion(), pq.flagE());
        out = wkS.rotation();
        PipelineStageRecords.WIResult wi = wd.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f10, f11, f12, wkS.yawSpeed(), wkS.pitchSpeed(), v2, f8, pq.prHit());
        out = wi.rotation();
        PipelineStageRecords.PAOut pa2 = pl.solve(ctx, target, cur, targetRot, out, gcdRaw,
            f11, f12, v2, pq.flagE(), false, f8, wi.yawSpeed(), wi.pitchSpeed());   // f_while[12]=false
        out = pa2.rotation();
        f10 = f10 && !v2 && !pq.flagE();
        stuckYawClass = quantClass(RotUtil.yawDelta(cur.yaw, out.yaw), g);
        stuckPitchClass = quantClass(out.pitch - cur.pitch, g);
        stuckCounter = 0;
        float speedYaw = quantCeil(Math.max(Math.abs(RotUtil.yawDelta(cur.yaw, out.yaw)), pa2.yawSpeed()), gcdRaw, true);
        float speedPitch = quantCeil(Math.max(Math.abs(out.pitch - cur.pitch), pa2.pitchSpeed()), gcdRaw, false);
        PipelineStageRecords.WaOut wa = wgMicro.solve(ctx, target, cur, out, gcdRaw,
            f10, f11, f12, false, f8, speedYaw, speedPitch);   // f_while[18]=false
        return wrPath(target, cur, targetRot, wa.rotation(), gcdRaw, f10, f11, f12,
            false, f8, wa.yawSpeed(), wa.pitchSpeed());             // f_while[19]=false
    }

    /**
     * was: Wv.m_super(pa, ORn, cg from, cg to, float f, float f2, double d, bl..bl4, float f3, boolean bl5)
     * (line 475) — near/full path after pD accepted the shortcut (catch-up burst included).
     */
    private FinalResult nearFullPath(NursTarget target, RotValue cur, RotValue to, float yawSpeedIn,
                                     float pitchSpeedIn, double gcdRaw, boolean bl, boolean bl2,
                                     boolean bl3, boolean bl4, float f3, boolean bl5) {
        float g = (float) Math.max(gcdRaw, MIN_GCD);
        float yawDiff = RotUtil.yawDelta(cur.yaw, to.yaw);
        float pitchDiff = to.pitch - cur.pitch;
        float yawStep = quant4(NursMath.clamp(yawDiff, -yawSpeedIn, yawSpeedIn), gcdRaw, true, false);
        float pitchStep = quant4(NursMath.clamp(pitchDiff, -pitchSpeedIn, pitchSpeedIn), gcdRaw, false, true);
        if (Math.abs(yawStep) <= g) {
            if (Math.abs(yawDiff) > g * 2.0f) {                         // f_try[24]=2.0
                yawStep = Math.signum(yawDiff) * g * rng.uniform(2.27362837f, 4.83737733f);   // f_double[2],[3]
                yawStep = quant4(yawStep, gcdRaw, true, true);          // f_while[40],[41]
            }
        }
        RotValue out = new RotValue(cur.yaw + yawStep,
            NursMath.clamp(cur.pitch + pitchStep, -90.0f, 90.0f));      // f_try[25],[26]
        out = candidateRecovery(target, cur, to, out, bl, bl2, gcdRaw,
            Math.abs(yawStep), Math.abs(pitchStep), false);             // f_while[42]=false
        out = wv.solve(ctx, target, cur, to, out, gcdRaw, false, bl, bl2);   // f_while[43]=false
        out = wk.solve(ctx, target, cur, to, out, gcdRaw, bl, bl2);
        out = wg.solve(ctx, target, cur, to, out, gcdRaw, false, bl, bl2, true, bl4);   // f_while[44]=false, f_while[45]=true
        PipelineStageRecords.WkResult wkS = wss.solve(ctx, target, cur, to, out, gcdRaw,
            false, bl, bl2, yawSpeedIn, pitchSpeedIn, true, f3, bl5);   // f_while[46]=false, f_while[47]=true
        out = wkS.rotation();
        PipelineStageRecords.WIResult wi = wd.solve(ctx, target, cur, to, out, gcdRaw,
            false, bl, bl2, wkS.yawSpeed(), wkS.pitchSpeed(), true, bl4, false);   // f_while[48..50]
        out = wi.rotation();
        PipelineStageRecords.PAOut pa2 = pl.solve(ctx, target, cur, to, out, gcdRaw,
            bl, bl2, true, bl5, bl3, bl4, wi.yawSpeed(), wi.pitchSpeed());   // f_while[51]=true
        out = pa2.rotation();
        float speedYaw = quantCeil(Math.max(Math.abs(RotUtil.yawDelta(cur.yaw, out.yaw)), pa2.yawSpeed()), gcdRaw, true);
        float speedPitch = quantCeil(Math.max(Math.abs(out.pitch - cur.pitch), pa2.pitchSpeed()), gcdRaw, false);
        PipelineStageRecords.WaOut wa = wgMicro.solve(ctx, target, cur, out, gcdRaw,
            false, bl, bl2, bl3, bl4, speedYaw, speedPitch);            // f_while[55]=false
        return wrPath(target, cur, to, wa.rotation(), gcdRaw, false, bl, bl2, bl3, bl4,
            wa.yawSpeed(), wa.pitchSpeed());                            // f_while[56]=false
    }

    /** was: Wv.m_super(pa, ORn, cg, cg, cg, d, bl..bl5, float, float) (line 514) — WR final stage. */
    private FinalResult wrPath(NursTarget target, RotValue cur, RotValue mid, RotValue to, double gcdRaw,
                               boolean zeroPitch, boolean useValidity, boolean skipValidity,
                               boolean b11, boolean b12, float yawSpeedIn, float pitchSpeedIn) {
        PipelineStageRecords.WnOut wn = wr.solve(ctx, target, cur, mid, to, gcdRaw,
            zeroPitch, useValidity, skipValidity, b11, b12, yawSpeedIn, pitchSpeedIn);
        return new FinalResult(wn.rotation(), wn.yawSpeed(), wn.pitchSpeed());
    }

    /**
     * was: Wv.m_super(pa, ORn, cg2, cg3, cg4, bl, bl2, d, f, f2, bl3) (line 385) —
     * candidate recovery (fractions 0.86/0.68/0.5/0.34/0.18).
     */
    private RotValue candidateRecovery(NursTarget target, RotValue cur, RotValue to, RotValue cand,
                                       boolean bl, boolean bl2, double gcdRaw, float f, float f2,
                                       boolean bl3) {
        if (cand == null || ctx.validity(target, cand) || !bl || bl2) {
            return cand;
        }
        float f3 = RotUtil.yawDelta(cur.yaw, cand.yaw);
        float f4 = cand.pitch - cur.pitch;
        float[] fracs = {0.86f, 0.68f, 0.5f, 0.34f, 0.18f};             // f_try[45..49]
        for (float frac : fracs) {
            RotValue c = new RotValue(
                cur.yaw + quant4(f3 * frac, gcdRaw, true, true),        // f_while[60],[61]
                NursMath.clamp(cur.pitch + quant4(f4 * frac, gcdRaw, false, true), -90.0f, 90.0f));   // f_while[62],[63]
            if (ctx.validity(target, c)) {
                return c;
            }
        }
        RotValue fb = clampedQuantStep(cur, to, gcdRaw, f, f2);
        return ctx.validity(target, fb) ? fb : (bl3 ? cur : cand);
    }

    /** was: Wv.m_super(cg, cg, double, float, float) (line 528) — clamped + anti-repeat-quantized step. */
    private RotValue clampedQuantStep(RotValue cur, RotValue to, double gcdRaw, float f, float f2) {
        float dy = NursMath.clamp(RotUtil.yawDelta(cur.yaw, to.yaw), -f, f);
        float dp = NursMath.clamp(to.pitch - cur.pitch, -f2, f2);
        dy = quant4(dy, gcdRaw, true, true);                            // f_while[64],[65]
        dp = quant4(dp, gcdRaw, false, true);                           // f_while[66],[67]
        return new RotValue(cur.yaw + dy, NursMath.clamp(cur.pitch + dp, -90.0f, 90.0f));
    }

    /**
     * was: Wv.m_super(float f, float f2, float f3, boolean bl) (line 375) — perturb-and-clamp:
     * amplitude 0.22..(bl?0.92:0.58), back-off clamp ±max(f3, |f2| − f3·U(1.6, 3.4)).
     */
    private float perturbClamp(float f, float f2, float f3, boolean bl) {
        float sign = Math.abs(f2) > DEAD ? Math.signum(f2)
            : (rng.uniform(0.0f, 1.0f) > 0.5f ? 1.0f : -1.0f);          // f_double[8]=0.5
        float f5 = f + sign * f3 * rng.uniform(0.22f, bl ? 0.92f : 0.58f);   // f_double[9..11]
        if (Math.abs(f2) > f3 * 3.0f) {                                 // f_try[57]=3.0
            float lim = Math.max(f3, Math.abs(f2) - f3 * rng.uniform(1.6f, 3.4f));   // f_double[12],[13]
            f5 = NursMath.clamp(f5, -lim, lim);
        }
        return f5;
    }

    /**
     * was: Wv.m_super(float f, double d, boolean bl, boolean bl2) (line 744) — floor/ceil proportional
     * quantizer + anti-repeat against the stuck slots (bl=false → pitch slot 17).
     */
    private float quant4(float f, double d, boolean yawAxis, boolean antiRepeat) {
        if (Math.abs(f) <= DEAD || d <= 1e-5) {                         // f_try[60]; f_double[15]
            return f;
        }
        float sign = Math.signum(f);
        float q = Math.abs(f) / (float) d;
        int n = Math.max(0, (int) Math.floor(q));                       // f_while[69]=0
        int n2 = Math.max(n, (int) Math.ceil(q));
        int n3 = rng.uniform(0.0f, 1.0f) < NursMath.clamp(q - n, 0.0f, 1.0f) ? n2 : n;   // proportional floor/ceil
        if (antiRepeat) {
            int last = yawAxis ? stuckYawClass : stuckPitchClass;       // f_transient[85],[86]
            if (n3 == Math.abs(last) && n3 > 0) {                       // f_while[70]=0
                n3 += rng.uniform(0.0f, 1.0f) > 0.5f ? 1 : -1;          // f_double[16]=0.5; f_while[71]=1
            }
        }
        return sign * n3 * (float) d;
    }

    /** was: Wv.m_super(float, double, float) (line 421) — dead-zone quantizer. */
    private float quant3(float f, double d, float min) {
        if (Math.abs(f) <= min) return 0.0f;                            // f_try[58]=0.0
        if (d <= 1e-5) return f;                                        // f_double[14]
        int n = Math.round(f / (float) d);
        if (n == 0) n = f > 0.0f ? 1 : -1;                              // f_while[68]=1 / f_static[5]=-1
        return n * (float) d;
    }

    /** was: Wv.m_super(float, double, boolean) (line 519) — speed floor quantizer. */
    private float quantCeil(float f, double d, boolean yawAxis) {
        if (d <= 1e-5) {                                                // f_double[17]
            return Math.max(yawAxis ? 0.35f : 0.25f, f);                // f_try[63],[64]
        }
        float k = yawAxis ? 0.35f : 0.25f;                              // f_try[65],[66]
        int n = Math.max(1, Math.round(Math.max(k, f) / (float) d));    // f_while[72]=1
        return n * (float) d;
    }

    /** was: Wv.m_super(float, double) (line 439) — quant class. */
    private int quantClass(float f, float g) {
        if (Math.abs(f) <= DEAD) return 0;                              // f_try[67]
        return Math.round(f / g);
    }

    /** was: Wv.m_super(long, float, boolean, boolean, boolean) (line 536) — scheduled-offset retimer. */
    private void retimer(long now, float g, boolean f7, boolean f8, boolean f9) {
        if (now < retimeGate) return;                                   // f_transient[80]=12
        float k = (f7 ? 0.35f : 0.0f) + (f8 ? 0.45f : 0.0f) + (f9 ? 0.55f : 0.0f);   // f_try[27..32]
        yawOffset = rng.uniform(-g * (0.46f + k * 0.42f), g * (0.58f + k * 0.68f));   // f_try[33..36]
        pitchOffset = rng.uniform(-g * (0.18f + k * 0.16f), g * (0.18f + k * 0.16f)); // f_try[37..40]
        speedMult = rng.uniform(0.97f - k * 0.02f, 1.03f + k * 0.02f);  // f_try[41..44] (written, never read)
        retimeGate = now + (long) rng.uniform(f9 ? 88.0f : 130.0f, f8 ? 220.0f : 380.0f);   // f_double[4..7]
    }

    /** was: Wo.m_super() — GCD from the player's mouse sensitivity (0.035 when no snapshot). */
    private double gcdRaw() {
        NursPlayer p = ctx != null && ctx.ctx() != null ? ctx.ctx().player : null;
        return p != null ? NursMath.gcdStep(p.sensitivity()) : 0.035;
    }
}
