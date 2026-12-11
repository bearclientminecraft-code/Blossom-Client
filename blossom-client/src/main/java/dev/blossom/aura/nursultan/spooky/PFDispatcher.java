package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Pre-processor / top-level dispatcher. Port of Nursultan {@code game.runtime.pF}.
 *
 * <p>Owns the sub-solvers (pJ movement planner, pM gate, pD early-exit decider, pr proximity
 * predictor, Wj noise), resolves configuration from world state (target box, distance, hit chance),
 * computes the suspicion/proximity score {@code clamp((2.85-d)/1.65 + 0.22·prHit, 0, 1)} and routes
 * between the reaim / fastPath (2-candidate-grid, cost |y|·0.72+|p|·0.72) / fullSolve paths.
 *
 * <p>Settings access: the original reads none directly — reach arrives via the SpookyContext param
 * ({@code pa.m_super(oRn)}) and mode flags are caller-supplied; this port therefore performs no
 * {@code AuraSettingsReader} reads (deviation from the task note, faithful to the source).
 *
 * <p>TEMP-BY-COORD: the original {@code pJ}/{@code pM} classes were not present in this decompile
 * batch; they have since been ported to {@link PJPlanner} / {@link PMGate} (same package) with the
 * exact accessor contracts pF consumes. {@code pD} and {@code pr} live in {@link PDDecider} and
 * {@link PRPredictor}.
 */
// was: pF
final class PFDispatcher {

    private static final double MIN_GCD = 0.035;         // was: f_while[0]
    private static final float DEAD = 1e-4f;             // was: f_static[78]
    private static final double CLOSE_RANGE = 2.85;      // was: f_while[1],[2]
    private static final double PROXIMITY_DIV = 1.65;    // was: f_while[3]
    private static final float PR_HIT_BONUS = 0.22f;     // was: f_static[15]
    private static final int MIN_VALUE = Integer.MIN_VALUE;

    private final NursRng rng = new NursRng();           // was: f_super[0] = Wj
    private final PJPlanner pJ = new PJPlanner();        // was: f_super[1]
    private final PMGate pM = new PMGate();              // was: f_super[2]
    private final PDDecider pD = new PDDecider();        // was: f_super[3]
    private final PRPredictor pr = new PRPredictor();    // was: f_super[4]

    private int lastTargetId = MIN_VALUE;                // was: f_super[5]
    private long reaimDeadline;                          // was: f_super[6]
    private float lastTargetAngle;                       // was: f_super[7]
    private float vertBiasEnvelope;                      // was: f_super[8]
    private float reaimYawJitter;                        // was: f_super[9]
    private float reaimPitchJitter;                      // was: f_super[10]
    private float cachedYawDelta;                        // was: f_super[11]
    private float cachedPitchDelta;                      // was: f_super[12]
    private long boxJitterDeadline;                      // was: f_super[13]
    private float boxFracX = 0.5f;                       // was: f_super[14] (ctor preset 0.5)
    private float boxFracY = 0.68f;                      // was: f_super[15] (ctor preset 0.68)
    private float boxFracZ = 0.5f;                       // was: f_super[16] (ctor preset 0.5)
    private boolean vertBiasLatch;                       // was: f_super[17]
    private boolean rememberLatch;                       // was: f_super[18]
    private boolean plannerLatch;                        // was: f_super[19]

    /** was: pF() ctor — presets slots 14..16 = (0.5, 0.68, 0.5). */
    PFDispatcher() {
        boxFracX = 0.5f;
        boxFracY = 0.68f;
        boxFracZ = 0.5f;
    }

    /** was: pF.m_super() — full reset. */
    public void reset() {
        lastTargetId = MIN_VALUE;
        reaimDeadline = 0L;
        lastTargetAngle = 0.0f; vertBiasEnvelope = 0.0f; reaimYawJitter = 0.0f; reaimPitchJitter = 0.0f;
        cachedYawDelta = 0.0f; cachedPitchDelta = 0.0f;
        boxJitterDeadline = 0L;
        boxFracX = 0.5f; boxFracY = 0.68f; boxFracZ = 0.5f;
        vertBiasLatch = false; rememberLatch = false; plannerLatch = false;
        rng.reset();
        pJ.reset();
        pM.reset();
        pD.reset();
        pr.reset();
    }

    /** was: pF.m_while() — "is the pM gate currently demanding correction". */
    public boolean gateDemanding() {
        return pM.demanding();
    }

    /** was: pF.m_super(int) — per-target reset (line 828). */
    private void perTargetReset(int entityId) {
        lastTargetId = entityId;
        reaimDeadline = 0L;
        lastTargetAngle = 0.0f; vertBiasEnvelope = 0.0f; reaimYawJitter = 0.0f; reaimPitchJitter = 0.0f;
        cachedYawDelta = 0.0f; cachedPitchDelta = 0.0f;
        boxJitterDeadline = 0L;
        boxFracX = 0.5f; boxFracY = 0.68f; boxFracZ = 0.5f;
        vertBiasLatch = false; rememberLatch = false; plannerLatch = false;
        rng.reset();
        pJ.reset();
        pM.reset();
        pD.reset();
        pr.reset();
    }

    /**
     * was: pF.m_super(pa, ORn, cg from, cg to, float yawSpeedIn, float pitchSpeedIn, double gcd,
     * boolean engage, boolean f11, boolean f12, boolean f9, boolean f8, boolean f7) (line 667) —
     * the 13-arg main solve. Produces the 11-component pQ result.
     */
    public PipelineStageRecords.PQResult solve(SpookyContext ctx, NursTarget target, RotValue from,
                                               RotValue to, float yawSpeedIn, float pitchSpeedIn, double gcd,
                                               boolean engage, boolean f11, boolean f12, boolean f9,
                                               boolean f8, boolean f7) {
        if (target == null || ctx == null || from == null || to == null) {
            return PipelineStageRecords.PQResult.passthrough(to, yawSpeedIn, pitchSpeedIn, engage, f12, f9);
        }
        if (lastTargetId != target.id()) {
            perTargetReset(target.id());
        }
        float g = (float) Math.max(gcd, MIN_GCD);
        NursVec3 targetPos = target.pos();                       // was: pW.m_static(oRn)
        NursVec3 lerpedPos = target.lerpedPos();                 // was: yY.m_this(1.0) — interpolated position
        BoxD box = target.shrunkBox();                           // was: pW.m_try(oRn)
        NursVec3 eye = ctx.ctx() != null ? ctx.ctx().player.eyePos() : NursVec3.ZERO;
        double dist = Math.hypot(eye.x() - targetPos.x(), eye.z() - targetPos.z());
        double boxDist = lerpedPos.distance(targetPos);
        float reach = ctx.param();                               // was: pa.m_super(oRn)
        boolean close = dist <= Math.min(CLOSE_RANGE, reach + 0.45) && boxDist <= reach + 1.35;   // f_static[13],[14]
        float vertBias = verticalBias(target, targetPos, close);
        plannerLatch = false;                                    // was: f_super[f_double[39]=19] = false
        boolean eyeToBox = boxGate(box, lerpedPos, dist);
        boolean prHit = pr.predict(ctx, target, box, lerpedPos, dist, reach);
        float proximity = NursMath.clamp(
            (float) ((CLOSE_RANGE - dist) / PROXIMITY_DIV) + (prHit ? PR_HIT_BONUS : 0.0f), 0.0f, 1.0f);
        // was: pM.m_super(..., var25_21 close, var27_24 boxGate/eyeToBox, var28_25 prHit, var10_9 f11)
        // (pF line 698) — the 12th arg is the boxGate boolean, not the vertical-bias angle.
        if (!pM.gate(ctx, target, from, to, box, lerpedPos, targetPos, dist, boxDist, reach, close,
                eyeToBox, prHit, f11)) {
            return new PipelineStageRecords.PQResult(to, yawSpeedIn, pitchSpeedIn,
                engage, f12, f9, false, false, proximity, eyeToBox, prHit);
        }
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        boolean bigYaw = Math.abs(yawDiff) > NursMath.clamp(96.0f - proximity * 18.0f, 72.0f, 96.0f);   // f_static[19..22]
        PipelineStageRecords.PDEarly early = pD.solve(from, to, g, proximity, vertBias, eyeToBox,
            f11, f9, f8, yawSpeedIn, pitchSpeedIn);
        if (early.tookShortcut() && !f11) {
            remember(from, early.rotation());
            return new PipelineStageRecords.PQResult(early.rotation(), early.yawSpeed(), early.pitchSpeed(),
                true, true, true, true, true, proximity, eyeToBox, prHit);
        }
        if (!f11) {
            if (bigYaw && eyeToBox) {
                RotValue fast = reaimNear(ctx, target, from, g, f8);
                remember(from, fast);
                return new PipelineStageRecords.PQResult(fast, yawSpeedIn, pitchSpeedIn,
                    engage && !prHit, false, false, false, true, proximity, eyeToBox, prHit);
            }
            RotValue full = fullSolve(ctx, target, from, to, g, proximity, vertBias,
                true, eyeToBox, f9 || prHit, f8, f7);
            return new PipelineStageRecords.PQResult(full, yawSpeedIn, pitchSpeedIn,
                engage && !prHit, false, f9 || plannerLatch || prHit, false, true,
                proximity, eyeToBox, prHit);
        }
        // f11 branch
        if (eyeToBox && bigYaw) {
            RotValue fast = fastPath(ctx, target, from, to, g, proximity, f9, f8);
            return new PipelineStageRecords.PQResult(fast, yawSpeedIn, pitchSpeedIn,
                false, false, true, false, true, proximity, eyeToBox, prHit);
        }
        RotValue full = fullSolve(ctx, target, from, to, g, proximity, vertBias,
            false, eyeToBox, f9 || prHit, f8, f7);
        return new PipelineStageRecords.PQResult(full, yawSpeedIn, pitchSpeedIn,
            engage && !prHit, f12, f9 || plannerLatch || prHit, false, true,
            proximity, eyeToBox, prHit);
    }

    /** was: pF.boxGate(OOCI, OOjo, double) (line 596) — expanded-box containment of the aim point. */
    private boolean boxGate(BoxD box, NursVec3 point, double dist) {
        boolean hit = box.shrink(0.025).contains(point);                                 // was: f_while[4]=0.025
        boolean inside = point.x() >= box.minX() - 0.34 && point.x() <= box.maxX() + 0.34   // f_while[5..8]=0.34
            && point.z() >= box.minZ() - 0.34 && point.z() <= box.maxZ() + 0.34
            && point.y() >= box.minY() - 0.45 && point.y() <= box.maxY() + 0.95;             // f_while[9]=0.45, [10]=0.95
        return hit || inside || dist <= Double.MAX_VALUE;                                    // f_while[11] (always-true tail gate)
    }

    /** was: pF.verticalBias(OOjo, boolean) (line 644) — drift toward the target's own angle + envelope growth. */
    private float verticalBias(NursTarget target, NursVec3 targetPos, boolean close) {
        if (!close) {
            vertBiasEnvelope = vertBiasEnvelope * 0.72f;                                     // f_static[129]
            vertBiasLatch = false;
            return 0.0f;                                                                     // f_static[130]
        }
        NursVec3 entPos = target.pos();   // was: yY.Pq()/UC() of the target entity
        float angle = (float) NursMath.atan2Deg(entPos.z() - targetPos.z(), entPos.x() - targetPos.x());
        float delta = vertBiasLatch ? NursMath.wrapDegrees(angle - lastTargetAngle) : 0.0f;  // f_static[131]=0.0
        lastTargetAngle = angle;
        vertBiasLatch = true;
        vertBiasEnvelope = vertBiasEnvelope * 0.68f
            + NursMath.clamp(Math.abs(delta) / 18.0f, 0.0f, 1.0f) * 0.32f;                   // f_static[132..136]
        return delta;
    }

    /**
     * was: pF.fastPath(pa, ORn, cg from, cg to, float g, float proximity, boolean bl, boolean bl2)
     * (line 544) — 10×6 candidate grid, cost |y|·0.72 + |p|·0.72.
     */
    private RotValue fastPath(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                              float g, float proximity, boolean bl, boolean bl2) {
        float yawLim = yawEnv(g, proximity, true, bl2);
        float pitchLim = pitchEnv(g, proximity, true);
        RotValue behind = RotUtil.lookAt(jitteredBoxPoint(target.shrunkBox(), true));
        float pitchRef = behind.pitch - from.pitch;
        float[] yawCands = new float[10];                                                    // f_transient[3]=10
        yawCands[0] = 0.82f;                                                                 // f_static[80]
        yawCands[1] = rng.signf() * g * rng.uniform(1.0f, 3.0f);                             // f_static[81..84]
        yawCands[2] = -rng.signf() * g * rng.uniform(1.0f, 3.0f);
        yawCands[3] = 7.5f;                                                                  // f_static[85]
        yawCands[4] = -7.5f;
        yawCands[5] = 15.0f;
        yawCands[6] = -15.0f;
        yawCands[7] = 26.0f;
        yawCands[8] = -26.0f;
        yawCands[9] = NursMath.clamp(RotUtil.yawDelta(from.yaw, to.yaw), -yawLim, yawLim);
        float[] pitchCands = new float[6];                                                   // f_transient[12]=6
        pitchCands[0] = NursMath.clamp(pitchRef, -pitchLim, pitchLim);
        pitchCands[1] = 0.0f;                                                                // f_static[91]
        pitchCands[2] = NursMath.clamp(to.pitch - from.pitch, -pitchLim, pitchLim);
        pitchCands[3] = NursMath.clamp(pitchRef * 0.58f, -pitchLim, pitchLim);               // f_static[92]
        pitchCands[4] = NursMath.clamp(pitchRef - 2.8f, -pitchLim, pitchLim);                // f_static[93]
        pitchCands[5] = NursMath.clamp(pitchRef - 5.0f, -pitchLim, pitchLim);                // f_static[94]
        RotValue best = null;
        double bestCost = Double.MAX_VALUE;                                                  // f_while[12]
        for (float y : yawCands) {
            for (float p : pitchCands) {
                RotValue cand = new RotValue(from.yaw + y,
                    NursMath.clamp(from.pitch + p, -90.0f, 90.0f));                          // f_static[95],[96]
                if (!ctx.validity(target, cand)) continue;
                double cost = Math.abs(y) * 0.72 + Math.abs(p) * 0.72;                       // f_while[13],[14]
                if (cost < bestCost) {
                    best = cand;
                    bestCost = cost;
                }
            }
        }
        if (best != null) return best;
        return clampedStep(from, behind, yawLim, pitchLim);
    }

    /** was: pF.driftFix(pa, ORn, cg, cg, float, float, float) (line 478) — 4-multiplier lerp scan + noise fallback. */
    private RotValue driftFix(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                              float yawLim, float pitchLim, float g) {
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = to.pitch - from.pitch;
        float[] mults = {0.82f, 0.66f, 0.48f, 0.3f};                                         // f_static[60..63]
        for (float m : mults) {
            RotValue cand = new RotValue(
                from.yaw + NursMath.lerp(m, yawDiff, yawLim),
                NursMath.clamp(from.pitch + NursMath.lerp(m, pitchDiff, pitchLim), -90.0f, 90.0f));
            if (ctx.validity(target, cand)) return cand;
        }
        RotValue cand = new RotValue(from.yaw + rng.jitterWalk(true, g * 0.22f),
            NursMath.clamp(from.pitch + rng.jitterWalk(false, g * 0.12f), -90.0f, 90.0f));   // f_static[66],[67]
        return ctx.validity(target, cand) ? cand : to;
    }

    /** was: pF.m_super(cg, cg, float, float) (line 944) — fastPath fallback single clamped step. */
    private RotValue clampedStep(RotValue from, RotValue to, float yawLim, float pitchLim) {
        float dy = NursMath.clamp(RotUtil.yawDelta(from.yaw, to.yaw), -yawLim, yawLim);
        float dp = NursMath.clamp(to.pitch - from.pitch, -pitchLim, pitchLim);
        return new RotValue(from.yaw + dy, NursMath.clamp(from.pitch + dp, -90.0f, 90.0f));
    }

    /** was: pF.fullSolve(pa, ORn, cg, cg, float g, float prox, float bias, bl..bl5) (line 890). */
    private RotValue fullSolve(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                               float g, float proximity, float vertBias, boolean bl, boolean bl2,
                               boolean bl3, boolean bl4, boolean bl5) {
        float yawDiff = RotUtil.yawDelta(from.yaw, to.yaw);
        float pitchDiff = to.pitch - from.pitch;
        if (Math.abs(yawDiff) <= g * 0.8f && Math.abs(pitchDiff) <= g * 0.55f) {             // f_static[44],[45]
            RotValue out = reaimAtTarget(ctx, target, from, to, g, bl, bl4);
            remember(from, out);
            return out;
        }
        PipelineStageRecords.PXResult pX = pJ.plan(yawDiff, pitchDiff, g, proximity,
            vertBiasEnvelope, vertBias, bl, bl2, bl3, bl4, bl5);
        plannerLatch = pX.latch();                                                           // f_double[76]=19
        float yawStep = settle(pX.yawStepB(), yawDiff, pX.yawStepA(), pX.yawClampLo());
        float pitchStep = settle(pX.pitchStepB(), pitchDiff, pX.yawLimiter(), pX.yawClampHi());
        if (rememberLatch && !pX.rederived()) {                                              // f_double[77]=18
            float yawLim = stepEnvYaw(g, Math.abs(yawDiff), bl, bl3, bl4) * pX.yawScale();
            float pitchLim = stepEnvPitch(g, Math.abs(pitchDiff), bl, bl3, bl4) * pX.pitchScale();
            yawStep = cachedYawDelta + NursMath.clamp(yawStep - cachedYawDelta, -yawLim, yawLim);
            pitchStep = cachedPitchDelta + NursMath.clamp(pitchStep - cachedPitchDelta, -pitchLim, pitchLim);
            yawStep = settle(yawStep, yawDiff, pX.yawStepA(), pX.yawClampLo());
            pitchStep = settle(pitchStep, pitchDiff, pX.yawLimiter(), pX.yawClampHi());
        }
        RotValue out = new RotValue(from.yaw + yawStep,
            NursMath.clamp(from.pitch + pitchStep, -90.0f, 90.0f));
        if (bl && !ctx.validity(target, out)) {
            out = driftFix(ctx, target, from, to, yawStep, pitchStep, g);
        }
        remember(from, out);
        return out;
    }

    /** was: pF.settle(f, f2, f3, f4) (line 950). */
    private float settle(float f, float f2, float f3, float f4) {
        float mag = Math.abs(f2);
        if (mag <= DEAD) return f;
        float s = Math.signum(f2);
        if (Math.signum(f) != s) return f2 * f3;
        float lim = mag * f3;
        if (Math.abs(f) < lim) return s * lim;
        return NursMath.clamp(f, -mag * f4, mag * f4);
    }

    /** was: pF.m_while(f, f2, bl, bl3, bl4) (line 969) — yaw step envelope. */
    private float stepEnvYaw(float f, float f2, boolean bl, boolean bl3, boolean bl4) {
        float k = (bl3 || bl4) ? 34.0f : 24.0f;                                              // f_static[70],[71]
        return Math.max(f * k, f2 * (bl ? 0.72f : 0.92f));                                   // f_static[72],[73]
    }

    /** was: pF.m_super(f, f2, bl, bl3, bl4) (line 798) — pitch step envelope. */
    private float stepEnvPitch(float f, float f2, boolean bl, boolean bl3, boolean bl4) {
        float k = (bl3 || bl4) ? 14.0f : 9.0f;                                               // f_static[74],[75]
        return Math.max(f * k, f2 * (bl ? 0.66f : 0.84f));                                   // f_static[76],[77]
    }

    /** was: pF.reaim (5-arg, line 813) — timed nudge re-aim around the current rotation. */
    private RotValue reaimNear(SpookyContext ctx, NursTarget target, RotValue from, float g, boolean bl) {
        long now = System.currentTimeMillis();
        if (now >= reaimDeadline) {
            float k = bl ? 1.0f : 0.0f;                                                      // f_static[32],[33]
            reaimYawJitter = rng.jitterWalk(true, g * (0.55f + k * 0.25f));                  // f_static[34],[35]
            reaimPitchJitter = rng.jitterWalk(false, g * (0.22f + k * 0.12f));               // f_static[36],[37]
            reaimDeadline = now + (long) rng.uniform(bl ? 90.0f : 145.0f, bl ? 210.0f : 360.0f);   // f_static[38..41]
        }
        RotValue out = new RotValue(from.yaw + reaimYawJitter,
            NursMath.clamp(from.pitch + reaimPitchJitter, -90.0f, 90.0f));
        return ctx.validity(target, out) ? out : from;
    }

    /** was: pF.reaim (7-arg, line 929) — timed nudge re-aim around the target rotation. */
    private RotValue reaimAtTarget(SpookyContext ctx, NursTarget target, RotValue from, RotValue to,
                                   float g, boolean bl, boolean bl2) {
        long now = System.currentTimeMillis();
        if (now >= reaimDeadline) {
            float k = bl2 ? 1.0f : 0.0f;                                                     // f_static[48],[49]
            reaimYawJitter = rng.jitterWalk(true, g * (0.28f + k * 0.18f));                  // f_static[50],[51]
            reaimPitchJitter = rng.jitterWalk(false, g * (0.16f + k * 0.08f));               // f_static[52],[53]
            reaimDeadline = now + (long) rng.uniform(bl2 ? 65.0f : 105.0f, bl2 ? 150.0f : 260.0f);  // f_static[54..57]
        }
        RotValue out = new RotValue(to.yaw + reaimYawJitter,
            NursMath.clamp(to.pitch + reaimPitchJitter, -90.0f, 90.0f));
        return !bl || ctx.validity(target, out) ? out : to;
    }

    /** was: pF.remember(cg from, cg to) (line 881). */
    private void remember(RotValue from, RotValue to) {
        cachedYawDelta = RotUtil.yawDelta(from.yaw, to.yaw);
        cachedPitchDelta = to.pitch - from.pitch;
        rememberLatch = true;
    }

    /** was: pF.yawEnv(f, f2, bl, bl2) (line 870). */
    private float yawEnv(float f, float f2, boolean bl, boolean bl2) {
        float lim = 42.0f - f2 * 7.5f - vertBiasEnvelope * 4.5f;                             // f_static[113..115]
        if (bl) lim += 10.0f;                                                                // f_static[116]
        if (bl2) lim += 4.0f;                                                                // f_static[117]
        return Math.max(f * 10.0f, NursMath.clamp(lim, 26.0f, bl ? 56.0f : 46.0f));          // f_static[118..121]
    }

    /** was: pF.pitchEnv(f, f2, bl) (line 501). */
    private float pitchEnv(float f, float f2, boolean bl) {
        float lim = 9.0f - f2 * 1.6f + (bl ? 2.2f : 0.0f);                                   // f_static[122..125]
        return Math.max(f * 3.0f, NursMath.clamp(lim, 5.0f, 12.0f));                         // f_static[126..128]
    }

    /** was: pF.m_super(OOCI, boolean) (line 770) — jittered box aim-point fractions. */
    private NursVec3 jitteredBoxPoint(BoxD box, boolean force) {
        long now = System.currentTimeMillis();
        if (force || now >= boxJitterDeadline) {
            boxFracX = NursMath.clamp(0.5f + rng.signf() * rng.uniform(0.08f, 0.28f), 0.2f, 0.8f);   // f_static[97..101]
            boxFracY = rng.uniform(0.58f, 0.86f);                                            // f_static[102],[103]
            boxFracZ = NursMath.clamp(0.5f + rng.uniform(-0.24f, 0.24f), 0.2f, 0.8f);        // f_static[104..108]
            boxJitterDeadline = now + (long) rng.uniform(58.0f, 155.0f);                     // f_static[109],[110]
        }
        return box.pointAt(boxFracX, boxFracY, boxFracZ);                                    // was: m_super(OOCI, f, f2, f3) line 497
    }

    // =====================================================================================
    // Sub-solvers: pJ (PJPlanner.java) and pM (PMGate.java) are ported top-level in this
    // package, delegating from the fields above. TEMP-BY-COORD below: the originals were
    // not in this decompile batch, and each carries exactly the accessor contract its
    // consumer (pF) reads, per the resolved spec.
    // =====================================================================================
}
