package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotUtil;

/**
 * Overshoot flick adjuster. Port of Nursultan {@code game.runtime.pE} (result record pZ → {@link AdjustResult}).
 *
 * <p>State slots ({@code pE.f_super Object[9]}): [0]=nextArmGate, [1]=startedAt, [2]=endAt,
 * [3]=pitchAmp, [4]=yawAmp, [5]=exponent, [6]=phase, [7]=pitchWobbleAmp, [8]=active.
 * All constants resolved from {@code pE.ntfClinit()}.
 */
// was: pE
final class PEAdjuster {
    private final NursRng rng;

    private long nextArmGate;     // was: f_super[0]
    private long startedAt;       // was: f_super[1]
    private long endAt;           // was: f_super[2]
    private float pitchAmp;       // was: f_super[3]
    private float yawAmp;         // was: f_super[4]
    private float exponent = 1.0f;// was: f_super[5] (ctor + reset both seed 1.0)
    private float phase;          // was: f_super[6]
    private float pitchWobble;    // was: f_super[7]
    private boolean active;       // was: f_super[8]

    PEAdjuster(NursRng rng) {
        this.rng = rng;
        this.exponent = 1.0f;   // was: ctor — f_super[f_transient[0]=5] = f_while[0] = 1.0f
    }

    /** was: pE.m_super() — reset table state. */
    void reset() {
        this.nextArmGate = 0L;
        this.startedAt = 0L;
        this.endAt = 0L;
        this.pitchAmp = 0.0f;
        this.yawAmp = 0.0f;
        this.exponent = 1.0f;
        this.phase = 0.0f;
        this.pitchWobble = 0.0f;
        this.active = false;
    }

    /** was: pE.m_super(pa,ORn,cg,cg,b,b,b,b). */
    AdjustResult adjust(SpookyContext pa, NursTarget tgt, RotValue curRot, RotValue tgtRot,
                        boolean hardRay, boolean flagB, boolean flagC, boolean detached) {
        long now = System.currentTimeMillis();
        if (deactivated(pa, flagB, flagC)) {          // was: helper1(pa,bl2,bl3)
            this.active = false;
        }
        if (now >= endAt) {                           // envelope finished
            this.active = false;
        }
        if (!active) {
            if (now >= nextArmGate && shouldArm(pa, tgt, curRot, tgtRot, hardRay, flagB, flagC, detached)) {
                arm(now);
            }
        }
        if (!active) {
            return AdjustResult.noOp();               // was: pZ.m_long()
        }
        float t = NursMath.clamp((float) (now - startedAt) / (float) Math.max(1L, endAt - startedAt), 0.0f, 1.0f);
        float s1 = (float) Math.sin((double) t * Math.PI);
        float s2 = 1.0f + (float) Math.sin((double) t * Math.PI * 2.0 + (double) phase) * 0.18f;
        float amp = NursMath.clamp((float) Math.pow(s1, exponent) * s2, 0.0f, 1.0f);
        float yawOff = yawAmp * amp;
        float pitchOff = pitchAmp * amp
            + (float) Math.sin((double) t * Math.PI * 3.35 + (double) phase) * pitchWobble * amp;
        boolean releaseAim = amp > 0.18f;   // was: f_while[12] = 0.18f (spec §2 claimed 1.0/"dead"; resolved from ntfClinit)
        return new AdjustResult(true, yawOff, pitchOff, releaseAim);
    }

    /** was: pE.m_super(pa,b,b) — true when the adjuster must deactivate. */
    private boolean deactivated(SpookyContext pa, boolean flagB, boolean flagC) {
        return flagB || flagC || pa.timer().elapsed() > 530L;
    }

    /** was: pE.m_while(pa,ORn,cg,cg,b,b,b,b) → shouldArm. */
    private boolean shouldArm(SpookyContext pa, NursTarget tgt, RotValue curRot, RotValue tgtRot,
                              boolean hardRay, boolean flagB, boolean flagC, boolean detached) {
        if (!hardRay || flagB || flagC || detached) {
            return false;
        }
        long wf = pa.timer().elapsed();
        if (wf < 42L || wf > 500L) {
            return false;
        }
        float yawErr = Math.abs(RotUtil.yawDelta(curRot.yaw, tgtRot.yaw));
        float pitchErr = Math.abs(tgtRot.pitch - curRot.pitch);
        if (yawErr > 4.5f || pitchErr > 2.35f) {
            return false;
        }
        NursCtx nc = pa.ctx();
        NursVec3 eye = nc != null ? nc.player.eyePos() : NursVec3.ZERO;
        double d = eye.distance(tgt.box().center());
        if (d > (double) (pa.param() + 0.9f)) {   // was: f_while[16] = 0.9f (spec §2 said 0.055; resolved from ntfClinit)
            return false;
        }
        float p = wf < 180L ? 0.055f : 0.09f;     // was: f_while[17] / f_while[18] (spec §2 said 0.09/0.18)
        if (yawErr < 1.7f && pitchErr < 0.65f) {
            p += 0.025f;
        }
        return rand() < (double) p;
    }

    /** was: pE.m_while(long) — arm the overshoot envelope. */
    private void arm(long now) {
        float sy = rand() > 0.5 ? 1.0f : -1.0f;
        float sp = rand() > 0.5 ? 1.0f : -1.0f;
        boolean big = rand() < 0.16;
        this.yawAmp = sy * (float) rng.uniform(big ? 0.72 : 0.32, big ? 1.45 : 0.92);
        this.pitchAmp = sp * (float) rng.uniform(0.12, big ? 0.82 : 0.48);
        this.exponent = (float) rng.uniform(0.82, big ? 1.32 : 1.12);
        this.phase = (float) rng.uniform(0.0, Math.PI * 2.0);
        this.pitchWobble = sy * (float) rng.uniform(big ? 0.08 : 0.035, big ? 0.28 : 0.14);
        this.startedAt = now;
        this.endAt = now + (long) rng.uniform(big ? 135.0 : 110.0, big ? 265.0 : 225.0);
        this.nextArmGate = now + (long) rng.uniform(big ? 720.0 : 560.0, big ? 1750.0 : 1350.0);
        this.active = true;
    }

    /** Math.random() stand-in on the held rng (uniform [0,1)). */
    private double rand() {
        return rng.uniform(0.0, 1.0);
    }
}
