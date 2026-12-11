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
 * Detached "pullback hold" planner. Port of Nursultan {@code game.runtime.pS}.
 *
 * <p>State slots ({@code pS.f_super Object[9]}): [0]=nextArmGate, [1]=holdStart, [2]=holdEnd,
 * [3]=releaseAt, [4]=dirX, [5]=dirZ, [6]=yOffset, [7]=spread, [8]=holdActive.
 * All constants resolved from {@code pS.ntfClinit()}.
 */
// was: pS
final class PSPlanner {
    private final NursRng rng;

    private long nextArmGate;    // was: f_super[0]
    private long holdStart;      // was: f_super[1]
    private long holdEnd;        // was: f_super[2]
    private long releaseAt;      // was: f_super[3]
    private float dirX;          // was: f_super[4]
    private float dirZ;          // was: f_super[5]
    private float yOffset;       // was: f_super[6]
    private float spread;        // was: f_super[7]
    private boolean holdActive;  // was: f_super[8]

    PSPlanner(NursRng rng) {
        this.rng = rng;
        this.dirX = 1.0f;   // was: ctor — f_super[f_try[0]=4] = 1.0f
    }

    /** was: pS.m_super() — reset table state. */
    void reset() {
        this.nextArmGate = 0L;
        this.holdStart = 0L;
        this.holdEnd = 0L;
        this.releaseAt = 0L;
        this.dirX = 0.08f;
        this.dirZ = 0.5f;
        this.yOffset = 0.08f;
        this.spread = 0.5f;
        this.holdActive = false;
    }

    /**
     * was: pS.m_super(pa,ORn,OOCI,OOjo,cg,cg,b,b,b).
     * {@code aimRot} = look rotation of {@code aimVec} (computed by the caller).
     */
    PullbackResult plan(SpookyContext pa, NursTarget tgt, BoxD box, NursVec3 aimVec,
                        RotValue curRot, RotValue aimRot, boolean hardRay, boolean flagB, boolean flagC) {
        long now = System.currentTimeMillis();
        if (deactivated(pa, flagB, flagC)) {          // was: helper1(pa,bl2,bl3)
            this.holdEnd = now;
            this.holdActive = false;
        }
        if (now >= holdEnd) {
            if (now >= nextArmGate && shouldArm(pa, tgt, curRot, aimRot, hardRay, flagB, flagC)) {
                arm(now, box);
            }
        }
        if (holdActive && now < releaseAt) {
            return new PullbackResult(aimVec, false, true);   // freeze aim
        }
        if (now >= releaseAt) {
            this.holdActive = false;
        }
        if (now >= holdEnd) {
            return PullbackResult.of(aimVec, false);          // idle
        }
        float t = NursMath.clamp((float) (now - holdStart) / (float) Math.max(1L, holdEnd - holdStart), 0.0f, 1.0f);
        float w = (float) Math.sin((double) t * Math.PI);
        if (w <= 0.08f) {
            return PullbackResult.of(aimVec, false);
        }
        NursVec3 center = box.center();                       // was: oOCI.m_transient()
        double hx = Math.max(0.08, (box.maxX() - box.minX()) * 0.5);
        double hz = Math.max(0.08, (box.maxZ() - box.minZ()) * 0.5);
        double h = box.maxY() - box.minY();
        NursVec3 pt = new NursVec3(
            center.x() + (double) dirX * (hx + (double) spread),
            NursMath.clamp(aimVec.y() + (double) yOffset, box.minY() - h * 0.18, box.maxY() + h * 0.16),
            center.z() + (double) dirZ * (hz + (double) spread));
        NursVec3 lerped = aimVec.lerp(pt, w);                 // was: per-axis OOCJ.m_try(w, a, b)
        NursCtx nc = pa.ctx();
        RotValue want = nc != null ? nc.lookRotation(lerped) : null;
        if (want == null) {
            return PullbackResult.of(aimVec, false);          // no player snapshot bound — degrade to idle
        }
        float yawErr = Math.abs(RotUtil.yawDelta(curRot.yaw, want.yaw));
        float pitchErr = Math.abs(want.pitch - curRot.pitch);
        if (catchupGate(now, t, yawErr, pitchErr, flagB, flagC)) {
            release(now);                                     // was: m_while(now)
            return new PullbackResult(aimVec, true, true);    // hand back / snap release
        }
        return PullbackResult.of(lerped, true);
    }

    /** was: pS.m_super(pa,b,b) — true when the hold must be torn down. */
    private boolean deactivated(SpookyContext pa, boolean flagB, boolean flagC) {
        return flagB || flagC || pa.timer().elapsed() > 545L;
    }

    /** was: pS.m_super(pa,ORn,cg,cg,b,b,b) → shouldArm. */
    private boolean shouldArm(SpookyContext pa, NursTarget tgt, RotValue curRot, RotValue aimRot,
                              boolean hardRay, boolean flagB, boolean flagC) {
        long now = System.currentTimeMillis();
        // decomp: bail when !hardRay || flagB || flagC || WF < 120 (same gate pattern as pE.shouldArm)
        if (!hardRay || flagB || flagC || pa.timer().elapsed() < 120L) {
            this.nextArmGate = now + (long) rng.uniform(110.0, 260.0);
            return false;
        }
        float yawErr = Math.abs(RotUtil.yawDelta(curRot.yaw, aimRot.yaw));
        float pitchErr = Math.abs(aimRot.pitch - curRot.pitch);
        if (yawErr > 5.8f || pitchErr > 2.65f) {
            this.nextArmGate = now + (long) rng.uniform(95.0, 210.0);
            return false;
        }
        NursCtx nc = pa.ctx();
        NursVec3 eye = nc != null ? nc.player.eyePos() : NursVec3.ZERO;
        double d = eye.distance(tgt.box().center());
        float p = NursMath.clamp((float) (3.6 - d) / 3.6f, 0.0f, 1.0f);
        float q = NursMath.clamp((5.8f - yawErr) / 5.8f, 0.0f, 1.0f);
        double chance = 0.12 + (double) p * 0.12 + (double) q * 0.16;
        if (rand() > chance) {
            this.nextArmGate = now + (long) rng.uniform(140.0, 360.0);
            return false;
        }
        return true;
    }

    /** was: pS.m_super(long, OOCI) — arm the pullback hold. */
    private void arm(long now, BoxD box) {
        double ang = rng.uniform(0.0, Math.PI * 2.0);
        this.dirX = (float) Math.cos(ang);
        this.dirZ = (float) Math.sin(ang);
        double h = box.maxY() - box.minY();
        boolean tall = rand() < 0.36;
        this.yOffset = (float) rng.uniform(-h * (tall ? 0.22 : 0.13), h * (tall ? 0.24 : 0.16));
        this.spread = (float) rng.uniform(tall ? 0.2 : 0.12, tall ? 0.42 : 0.26);
        this.holdStart = now;
        this.holdEnd = now + (long) rng.uniform(tall ? 230.0 : 190.0, tall ? 420.0 : 340.0);
        this.nextArmGate = now + (long) rng.uniform(tall ? 620.0 : 460.0, tall ? 1250.0 : 980.0);
        this.holdActive = true;
        this.releaseAt = 0L;   // was: f_super[f_try[40]=3] = f_long[7] = 0L (freeze branch stays inert until release())
    }

    /** was: pS.m_while(long) — catch-up release. */
    private void release(long now) {
        this.holdEnd = now;
        this.holdActive = false;
        this.releaseAt = now + (long) rng.uniform(95.0, 165.0);
    }

    /** was: pS.m_super(long,float,float,float,b,b) — catch-up gate. */
    private boolean catchupGate(long now, float t, float yawErr, float pitchErr, boolean flagB, boolean flagC) {
        if (flagB || flagC || t < 0.34f) {
            return false;
        }
        boolean ok1 = yawErr <= 1.75f && pitchErr <= 0.95f;
        boolean ok2 = t >= 0.72f && yawErr <= 4.2f && pitchErr <= 2.0f;
        return ok1 || ok2 || now >= holdEnd - 45L;
    }

    /** Math.random() stand-in on the held rng (uniform [0,1)). */
    private double rand() {
        return rng.uniform(0.0, 1.0);
    }
}
