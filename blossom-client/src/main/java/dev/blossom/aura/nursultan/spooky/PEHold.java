package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Detached hold-point driver with wall-escape scan. Port of Nursultan {@code game.runtime.pe}
 * (result record po → {@link HoldResult}).
 *
 * <p>State slots ({@code pe.f_super Object[6]}): [0]=nextGate, [1]=startedAt, [2]=endAt,
 * [3]=holdPoint, [4]=holdRotation, [5]=phase. Phase enum {@code pq}: 0=IDLE, 1=HOLDING, 2=UNWIND.
 * All constants resolved from {@code pe.ntfClinit()}.
 */
// was: pe
final class PEHold {
    private static final int IDLE = 0;      // was: pq.staticFields[0]
    private static final int HOLDING = 1;   // was: pq.staticFields[1]
    private static final int UNWIND = 2;    // was: pq.staticFields[2]

    private final NursRng rng;

    private long nextGate;             // was: f_super[0]
    private long startedAt;            // was: f_super[1]
    private long endAt;                // was: f_super[2]
    private NursVec3 holdPoint;        // was: f_super[3]
    private RotValue holdRotation;     // was: f_super[4]
    private int phase = IDLE;          // was: f_super[5]

    PEHold(NursRng rng) {
        this.rng = rng;
        this.phase = IDLE;   // was: ctor — f_super[f_try[1]=5] = pq[0]
    }

    /** was: pe.m_super() — full reset (gate included). */
    void reset() {
        this.nextGate = 0L;
        this.startedAt = 0L;
        this.endAt = 0L;
        this.holdPoint = null;
        this.holdRotation = null;
        this.phase = IDLE;
    }

    /** was: pe.m_super(long, boolean) — reset; keeps the arm gate when {@code keepGate}. */
    private void reset(long now, boolean keepGate) {
        this.phase = IDLE;
        this.startedAt = 0L;
        this.endAt = 0L;
        this.holdPoint = null;
        this.holdRotation = null;
        if (!keepGate && now >= nextGate) {
            this.nextGate = now + (long) rng.uniform(260.0, 680.0);
        }
    }

    /** was: pe.m_super(pa,ORn,OOCI,OOjo,cg,b,b,b,b). */
    HoldResult plan(SpookyContext pa, NursTarget tgt, BoxD box, NursVec3 aimPt, RotValue curRot,
                    boolean hardRay, boolean flagB, boolean flagC, boolean flagD) {
        long now = System.currentTimeMillis();
        if (resetCond(pa, flagC, flagD)) {            // was: helper1(pa,bl2,bl3,bl4)
            reset(now, false);
        }
        NursCtx nc = pa.ctx();
        RotValue want = nc != null ? nc.lookRotation(aimPt) : null;
        if (want == null) {
            return HoldResult.point(aimPt, new RotValue(0.0f, 0.0f));   // no player snapshot bound — degrade to idle
        }
        if (phase == IDLE) {
            if (now >= nextGate && shouldArm(pa, tgt, curRot, want, hardRay, flagB, flagC)
                && !tryArm(pa, tgt, now, box, aimPt, curRot, want)) {
                this.nextGate = now + (long) rng.uniform(85.0, 180.0);
            }
        }
        if (phase == IDLE) {
            return HoldResult.point(aimPt, want);     // was: po.m_super(aimPt, want)
        }
        if (now >= endAt) {
            if (phase == HOLDING) {
                this.phase = UNWIND;
                this.startedAt = now;
                this.endAt = now + (long) rng.uniform(145.0, 235.0);
            } else {
                reset(now, true);
                return HoldResult.point(aimPt, want);
            }
        }
        float t = NursMath.clamp((float) (now - startedAt) / (float) Math.max(1L, endAt - startedAt), 0.0f, 1.0f);
        if (phase == HOLDING) {
            float k = easeOut(t);                     // was: m_while(f) = 1 − (1−t)^2.2
            NursVec3 pt = lerpN(aimPt, holdPoint, k);
            return new HoldResult(pt, holdRotation, true, false);
        }
        float k = 1.0f - easeIn(t);                   // UNWIND: 1 − t^0.38
        NursVec3 pt = lerpN(aimPt, holdPoint, k);
        RotValue rot = blendRot(holdRotation, want, 1.0f - k);
        return new HoldResult(pt, rot, true, true);
    }

    /** was: pe.m_super(pa,b,b,b) — true when the driver must hard-reset. */
    private boolean resetCond(SpookyContext pa, boolean flagC, boolean flagD) {
        return flagC || flagD || pa.timer().elapsed() > 540L;
    }

    /** was: pe.m_super(pa,ORn,cg,cg,b,b,b) → shouldArm. */
    private boolean shouldArm(SpookyContext pa, NursTarget tgt, RotValue curRot, RotValue want,
                              boolean hardRay, boolean flagB, boolean flagC) {
        if (!hardRay || flagB || flagC || curRot == null) {
            return false;
        }
        long wf = pa.timer().elapsed();
        if (wf < 135L || wf > 485L) {
            return false;
        }
        float yawErr = Math.abs(RotUtil.yawDelta(curRot.yaw, want.yaw));
        float pitchErr = Math.abs(want.pitch - curRot.pitch);
        if (yawErr > 4.8f || pitchErr > 2.35f) {
            return false;
        }
        NursCtx nc = pa.ctx();
        NursVec3 eye = nc != null ? nc.player.eyePos() : NursVec3.ZERO;
        double d = eye.distance(tgt.box().center());
        if (d > (double) (pa.param() + 0.7f)) {   // was: f_while[7] = 0.7f (spec §6 said 0.1; resolved from ntfClinit)
            return false;
        }
        return rand() < 0.34;
    }

    /** was: pe.m_super(pa,ORn,long,OOCI,OOjo,cg,cg) — tryArm. */
    private boolean tryArm(SpookyContext pa, NursTarget tgt, long now, BoxD box, NursVec3 aimPt,
                           RotValue curRot, RotValue want) {
        this.holdRotation = escapeScan(pa, tgt, curRot, want);   // store f_super[4]
        if (holdRotation == null) {
            return false;
        }
        double ang = rng.uniform(0.0, Math.PI * 2.0);
        double h = box.maxY() - box.minY();
        double hx = Math.max(0.08, (box.maxX() - box.minX()) * 0.5);
        double hz = Math.max(0.08, (box.maxZ() - box.minZ()) * 0.5);
        double d3 = rng.uniform(1.05, 1.85);
        double d4 = rng.uniform(-h * 0.22, h * 0.18);
        NursVec3 center = box.center();
        this.holdPoint = new NursVec3(
            center.x() + Math.cos(ang) * (hx + d3),
            NursMath.clamp(aimPt.y() + d4, box.minY() - h * 0.28, box.maxY() + h * 0.22),
            center.z() + Math.sin(ang) * (hz + d3));
        this.phase = HOLDING;
        this.startedAt = now;
        this.endAt = now + (long) rng.uniform(145.0, 245.0);
        this.nextGate = now + (long) rng.uniform(520.0, 1180.0);
        return true;
    }

    /**
     * was: pe.m_super(pa,ORn,cg,cg) — escape scan.
     * Grid of yaw offsets {14, 18.5, 23, 28.5, 34, 41, −16, −22, −30, −38} × pitch offsets
     * {0, ±3.5, ±6.5, ±10, ±14}. Keeps rotations whose validity oracle FAILS (look-away), scores
     * {@code yawDist + 1.75·pitchDist} and requires ≥16° yaw distance from the target
     * (the {@code f8} local CFR lost = yaw distance, per spec flagged item 2).
     */
    private RotValue escapeScan(SpookyContext pa, NursTarget tgt, RotValue curRot, RotValue want) {
        float baseYaw = curRot == null ? want.yaw : curRot.yaw;
        float basePitch = curRot == null ? want.pitch : curRot.pitch;
        float dy = RotUtil.yawDelta(baseYaw, want.yaw);
        float sy = Math.abs(dy) > 0.1f
            ? -Math.signum(dy)
            : (rand() > 0.5 ? 1.0f : -1.0f);   // was: f_while[8] = 0.1f (spec §6 said 14.0; resolved from ntfClinit)
        float sp = rand() > 0.5 ? 1.0f : -1.0f;
        float[] yawGrid = {14.0f, 18.5f, 23.0f, 28.5f, 34.0f, 41.0f, -16.0f, -22.0f, -30.0f, -38.0f};
        float[] pitchGrid = {0.0f, 3.5f, -3.5f, 6.5f, -6.5f, 10.0f, -10.0f, 14.0f, -14.0f};
        RotValue best = null;
        float bestScore = 0.0f;
        for (float yawOff : yawGrid) {
            for (float pitchOff : pitchGrid) {
                RotValue cand = new RotValue(baseYaw + sy * yawOff, NursMath.clamp(basePitch + sp * pitchOff, -90.0f, 90.0f));
                if (pa.validity(tgt, cand)) {
                    continue;   // decomp: valid candidates are skipped — the hold rotation must NOT reach the target
                }
                float yawDist = Math.abs(RotUtil.yawDelta(want.yaw, cand.yaw));
                float pitchDist = Math.abs(cand.pitch - want.pitch);
                float score = yawDist + pitchDist * 1.75f;
                if (yawDist >= 16.0f && score > bestScore) {
                    best = cand;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    /** was: pe.m_super(OOjo,OOjo,float) — null-safe per-axis lerp. */
    private static NursVec3 lerpN(NursVec3 from, NursVec3 to, float t) {
        if (to == null) {
            return from;
        }
        return from.lerp(to, t);
    }

    /** was: pe.m_super(cg,cg,float) — blend rotation toward {@code to}. */
    private static RotValue blendRot(RotValue from, RotValue to, float t) {
        if (from == null) {
            return to;
        }
        return new RotValue(
            from.yaw + RotUtil.yawDelta(from.yaw, to.yaw) * t,
            NursMath.clamp(NursMath.lerp(t, from.pitch, to.pitch), -90.0f, 90.0f));
    }

    /** was: pe.m_while(float) — easeOut 1−(1−t)^2.2. */
    private float easeOut(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 2.2);
    }

    /** was: pe.m_super(float) — easeIn t^0.38. */
    private float easeIn(float t) {
        return (float) Math.pow(t, 0.38);
    }

    /** Math.random() stand-in on the held rng (uniform [0,1)). */
    private double rand() {
        return rng.uniform(0.0, 1.0);
    }
}
