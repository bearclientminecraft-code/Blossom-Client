package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Spooky planner — the 14-stage plan() pipeline. Port of Nursultan {@code game.runtime.pR}.
 *
 * <p>Sub-stage slots ({@code pR.f_super Object[7]}): [0]=pS, [1]=pE, [2]=px, [3]=pk, [4]=pc, [5]=pe,
 * [6]=pd. The validity oracle is {@link SpookyContext#validity}. The {@code pi.distance} metric is the
 * eye-to-box-center distance (SUBSTITUTION: the original used {@code yY.m_this(1.0f).m_transient(box
 * center)} — GameAccess has no separate metric; {@code NursPlayer.eyePos} is documented as the
 * tick-1.0 interpolated eye, so {@code eye.distance(box.center())} is the same quantity).
 * All constants resolved from {@code pR.ntfClinit()}.
 */
// was: pR
public final class SpookyPlanner {
    private static final float[] PITCH_CLAMP = {-90.0f, 90.0f};   // was: pR.f_while[0..1]

    private final SpookyContext ctx;
    private final GameAccess game;
    private final NursRng rng = new NursRng();

    private final PSPlanner ps;          // was: f_super[0]
    private final PEAdjuster peAdjust;   // was: f_super[1]
    private final PXSnap px;             // was: f_super[2]
    private final PKFixer pk;            // was: f_super[3]
    private final PCFixer pc;            // was: f_super[4]
    private final PEHold peHold;         // was: f_super[5]
    private final AimPointEngine pd;     // was: f_super[6]

    public SpookyPlanner(SpookyContext ctx, GameAccess game) {
        this.ctx = ctx;
        this.game = game;
        this.ps = new PSPlanner(rng);
        this.peAdjust = new PEAdjuster(rng);
        this.px = new PXSnap(rng);
        this.pk = new PKFixer(rng);
        this.pc = new PCFixer(rng);
        this.peHold = new PEHold(rng);
        this.pd = new AimPointEngine(ctx, rng);
    }

    /** was: pR.m_super() — reset every sub-stage (order: pd, pS, pE, px, pk, pc, pe). */
    public void reset() {
        pd.reset();
        ps.reset();
        peAdjust.reset();
        px.reset();
        pk.reset();
        pc.reset();
        peHold.reset();
    }

    /**
     * was: pR.m_super(pa,ORn,cg,cg,b,b,b) — the plan() pipeline.
     * {@code v5}/{@code v6}/{@code v7} are the caller's flow flags, forwarded verbatim.
     */
    public PiPlan plan(NursTarget target, RotValue from, RotValue to, boolean v5, boolean v6, boolean v7) {
        boolean hardCur = ctx.validity(target, from);      // was: pa.m_super(oRn, cg2)
        boolean hardSrv = ctx.validity(target, to);        // was: pa.m_super(oRn, cg4)
        NursCtx nc = ctx.ctx();
        NursVec3 eye = nc != null && nc.player.eyePos() != null ? nc.player.eyePos() : NursVec3.ZERO;
        BoxD box = target.box();                           // was: pW.m_try(oRn)

        // 1. primary aim point (pd wall-escape point)
        NursVec3 escPt = pd.aimPoint(box, target, hardCur, v5, v7);

        // 2. detached hold driver (pe)
        HoldResult po = peHold.plan(ctx, target, box, escPt, from, hardCur, v5, v6, v7);

        // 3. special result (po detached → pn, else pS pullback hold)
        RotValue poLook = clampedLook(po.point());         // was: var19_15
        PullbackResult pn = po.specialA()
            ? new PullbackResult(po.point(), true, po.specialB())
            : ps.plan(ctx, target, box, po.point(), from, poLook, hardCur, v5, v6);

        // 4. aim rotation for this tick
        RotValue pnLook = clampedLook(pn.point());         // was: var21_17
        RotValue rot = pn.detached()
            ? (po.specialA() ? po.rotation() : pnLook)
            : candidateSearch(ctx, target, from, pnLook, box, pn.point(), hardCur);

        // 5. hold-aim refine (pc #1)
        boolean holdAim = hardCur && !pn.detached() && !pn.pullback();   // was: var11_19
        if (holdAim) {
            rot = pc.fix(ctx, target, from, rot, hardCur, v6, v5, false);
        }

        // 6. snap thresholds vs the pn look rotation
        float yawErrPre = Math.abs(RotUtil.yawDelta(from.yaw, pnLook.yaw));    // was: var24_21
        float pitchErrPre = Math.abs(pnLook.pitch - from.pitch);               // was: var25_22
        boolean overshoot = false;                                             // was: var26_23
        if (!holdAim && !pn.detached() && hardCur) {
            if (yawErrPre <= 2.4f) {
                if (pitchErrPre <= 1.15f && !v6) {
                    SnapResult snap = px.snap(ctx, target, from, rot, hardCur, v5, v6, v7);
                    rot = snap.rotation();
                    overshoot = snap.locked();
                }
            }
        }

        // 7. overshoot flick offsets (pE)
        AdjustResult adj = holdAim
            ? AdjustResult.noOp()
            : peAdjust.adjust(ctx, target, from, rot, hardCur, v5, v6, pn.detached());
        if (adj.active()) {
            rot = new RotValue(rot.yaw + adj.yawOffset(),
                NursMath.clamp(rot.pitch + adj.pitchOffset(), -90.0f, 90.0f));
        }
        boolean releaseAim = adj.releaseAim();             // was: var8_26

        // 8. keep-pitch decision
        boolean holdPitch = !releaseAim
            && keepPitchGate(ctx, target, from, rot, hardCur, pn.detached(), pn.pullback());   // was: var9_27
        if (holdPitch) {
            rot = new RotValue(rot.yaw, from.pitch);
        }

        // 9. micro-jitter refine (pk) — always runs
        boolean aggressive = v5 && v7;                     // was: v2
        boolean pkFlagC = pn.detached() || releaseAim;     // was: v3
        rot = pk.fix(ctx, target, from, rot, v6, aggressive, pkFlagC);

        // 10. target-fix refine (pc #2) — always runs
        boolean pcFlagD = pn.detached() || releaseAim;     // was: v5'
        rot = pc.fix(ctx, target, from, rot, hardCur, v6, v5, pcFlagD);

        // 11. final errors + distance metric
        float yawErr = Math.abs(RotUtil.yawDelta(from.yaw, rot.yaw));          // was: var29_29
        float pitchErr = Math.abs(rot.pitch - from.pitch);                     // was: var30_30
        double dist = eye.distance(box.center());                              // was: var31_31 (see class doc)

        // 12. urgent-catch-up / skip decision
        boolean urgentCatchup;                             // was: var33_32
        if (pn.detached() || pn.pullback() || po.specialB() || releaseAim || !hardCur) {
            urgentCatchup = true;
        } else if (yawErr > NursMath.clamp(7.0f + (float) dist * 1.6f, 8.0f, 15.5f)) {
            urgentCatchup = true;
        } else if (v7 && v5) {
            urgentCatchup = yawErr > 2.8f || pitchErr > 1.35f;
        } else {
            urgentCatchup = false;
        }

        // 13. detached / pullback flags for pi
        boolean detachedAim = pn.detached() || releaseAim || po.specialA();    // was: v7'
        boolean pullbackFlick = pn.pullback() || po.specialB();                // was: v8

        // 14. result
        return new PiPlan(rot, hardCur, hardSrv, urgentCatchup, holdPitch, detachedAim, overshoot,
            pullbackFlick, yawErr, pitchErr, dist);
    }

    /** was: pR.m_while(pa,ORn,cg,cg,b,b,b) — keep-pitch gate. */
    private boolean keepPitchGate(SpookyContext pa, NursTarget tgt, RotValue cur, RotValue rot,
                                  boolean hardCur, boolean detached, boolean pullback) {
        if (!hardCur) {
            return false;
        }
        float dPitch = Math.abs(rot.pitch - cur.pitch);
        if (pullback && dPitch > 1.2f) {
            return false;
        }
        if (pa.validity(tgt, new RotValue(rot.yaw, cur.pitch))) {
            return true;
        }
        if (detached) {
            return true;
        }
        if (dPitch > 1.15f) {
            return false;
        }
        float dy = RotUtil.yawDelta(cur.yaw, rot.yaw);
        return pa.validity(tgt, new RotValue(cur.yaw + dy * 0.62f, cur.pitch));
    }

    /** was: pR.m_super(pa,ORn,cg,cg,OOCI,OOjo,b) — near-target shortcut + 9-candidate fallback search. */
    private RotValue candidateSearch(SpookyContext pa, NursTarget tgt, RotValue cur, RotValue targetRot,
                                     BoxD box, NursVec3 point, boolean hardCur) {
        if (hardCur && pa.validity(tgt, cur)) {
            float yawErr = Math.abs(RotUtil.yawDelta(cur.yaw, targetRot.yaw));
            float pitchErr = Math.abs(targetRot.pitch - cur.pitch);
            if (yawErr <= 4.5f && pitchErr <= 2.0f) {
                return targetRot;
            }
            RotValue stepped = new RotValue(
                cur.yaw + RotUtil.yawDelta(cur.yaw, targetRot.yaw) * 0.38f,
                NursMath.clamp(cur.pitch + (targetRot.pitch - cur.pitch) * 0.28f, -90.0f, 90.0f));
            if (pa.validity(tgt, stepped)) {
                return stepped;
            }
            RotValue keepPitch = new RotValue(targetRot.yaw, cur.pitch);
            if (pa.validity(tgt, keepPitch)) {
                return keepPitch;
            }
            return pa.validity(tgt, targetRot) ? targetRot : cur;
        }
        RotValue best = pa.validity(tgt, targetRot) ? targetRot : null;
        double bestScore = best == null ? Double.MAX_VALUE : metric(cur, best);
        NursCtx nc = ctx.ctx();
        NursVec3 nearest = nc != null ? game.nearestBoxPoint(nc.player, tgt, 0.0) : null;   // was: pW.m_super(oRn, eye)
        NursVec3 nearestCand = nearest != null ? nearest : box.center();
        NursVec3[] candidates = {
            point,                          // [0] detached/drift point
            box.center(),                   // [1]
            nearestCand,                    // [2]
            box.pointAt(0.5, 0.54, 0.5),    // [3]
            box.pointAt(0.5, 0.74, 0.5),    // [4]
            box.pointAt(0.32, 0.67, 0.5),   // [5]
            box.pointAt(0.68, 0.67, 0.5),   // [6]
            pd.basePoint(box),              // [7]
            pd.jitteredBasePoint(box)       // [8]
        };
        for (NursVec3 cand : candidates) {
            RotValue rot = clampedLook(cand);
            if (!pa.validity(tgt, rot)) {
                continue;
            }
            double d2 = metric(cur, rot);
            if (d2 < bestScore) {
                best = rot;
                bestScore = d2;
            }
        }
        return best == null ? targetRot : best;
    }

    /** was: pR.m_super(cg, cg) — angular distance metric 0.88·|Δyaw| + 1.42·|Δpitch|. */
    private double metric(RotValue a, RotValue b) {
        return (double) Math.abs(RotUtil.yawDelta(a.yaw, b.yaw)) * 0.88
            + (double) Math.abs(b.pitch - a.pitch) * 1.42;
    }

    /** was: pR.m_super(OOjo) — look rotation with pitch clamped to ±90. */
    private RotValue clampedLook(NursVec3 point) {
        NursCtx nc = ctx.ctx();
        RotValue look = nc != null ? nc.lookRotation(point) : new RotValue(0.0f, 0.0f);
        return new RotValue(look.yaw, NursMath.clamp(look.pitch, PITCH_CLAMP[0], PITCH_CLAMP[1]));
    }
}
