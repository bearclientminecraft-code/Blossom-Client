package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Package-private result records of the Spooky pipeline stages.
 * was: WW (Wp output), Wf (Ws output), WL (WB output), Wb (WB helper), Wi (WR helper),
 *      Wk (WS output), WI (Wd output), pA (pl output), Wa (Wg output), Wn (WR output),
 *      Wx (Wc plan), pQ (pF output), pX (pJ output), pD (pD early-exit output).
 *
 * Accessor-name quirks of the originals are documented per record; component order here follows the
 * original constructor argument order (decompiled source wins over the spec tables).
 */
final class PipelineStageRecords {

    private PipelineStageRecords() {}

    /** was: WW — record (yawDelta, pitchDelta) returned by Wp. */
    record WpResult(float yawDelta, float pitchDelta) {}

    /** was: Wf — record (yawSpeed, pitchSpeed) returned by Ws. */
    record WfResult(float yawSpeed, float pitchSpeed) {}

    /**
     * was: WL — record returned by WB.
     * Constructor order (yawDelta, pitchDelta, yawSpeed, pitchSpeed, flag).
     * Accessor quirk of the original: m_long()=yawDelta, m_while()=pitchDelta, m_super()=flag,
     * m_static()=yawSpeed, m_try()=pitchSpeed (Wv reads it that way).
     */
    record WBResult(float yawDelta, float pitchDelta, float yawSpeed, float pitchSpeed, boolean flag) {}

    /** was: Wb — 2-float helper record (yaw, pitch) used by WB validity/spiral fixes. */
    record WbFix(float yaw, float pitch) {}

    /** was: Wi — 2-float helper record (yaw, pitch) returned by WR crawlAvoid. */
    record WiPair(float yaw, float pitch) {}

    /** was: Wk — record (rotation, yawSpeed, pitchSpeed, active); m_super(cg,f,f2) = inactive factory. */
    record WkResult(RotValue rotation, float yawSpeed, float pitchSpeed, boolean active) {
        static WkResult inactive(RotValue rotation, float yawSpeed, float pitchSpeed) {
            return new WkResult(rotation, yawSpeed, pitchSpeed, false);   // was: Wk.m_super(cg,f,f2)
        }
    }

    /** was: WI — record (rotation, yawSpeed, pitchSpeed, active); m_super(cg,f,f2) = inactive factory. */
    record WIResult(RotValue rotation, float yawSpeed, float pitchSpeed, boolean active) {
        static WIResult inactive(RotValue rotation, float yawSpeed, float pitchSpeed) {
            return new WIResult(rotation, yawSpeed, pitchSpeed, false);   // was: WI.m_super(cg,f,f2)
        }
    }

    /** was: pA — record (rotation, yawSpeed, pitchSpeed); output of pl. */
    record PAOut(RotValue rotation, float yawSpeed, float pitchSpeed) {}

    /** was: Wa — record (rotation, yawSpeed, pitchSpeed); output of Wg. */
    record WaOut(RotValue rotation, float yawSpeed, float pitchSpeed) {}

    /** was: Wn — record (rotation, yawSpeed, pitchSpeed); output of WR. */
    record WnOut(RotValue rotation, float yawSpeed, float pitchSpeed) {}

    /**
     * was: Wx — plan record produced by the Wc pattern memory (WS path).
     * Accessor mapping pinned by WS.m_super: m_static()=valid, m_transient()=rotation,
     * m_super()=yawDelta, m_try()=pitchDelta, m_long()=yawSpeed, m_while()=pitchSpeed.
     */
    record WxPlan(boolean valid, RotValue rotation, float yawDelta, float pitchDelta,
                  float yawSpeed, float pitchSpeed) {}

    /**
     * was: pQ — 11-component result of pF. Component order fixed by pF's constructor calls:
     * (rotation, yawSpeed, pitchSpeed, flagA, flagB, flagC, flagD, flagE, suspicion, boxHit, prHit).
     * Accessor mapping pinned by Wv.m_super: m_protected()=rotation, m_double()=yawSpeed,
     * m_static()=pitchSpeed, m_while()=flagA, m_const()=flagB, m_try()=flagC, m_transient()=flagD,
     * m_this()=flagE, m_long()=suspicion, m_interface()=boxHit, m_super()=prHit.
     */
    record PQResult(RotValue rotation, float yawSpeed, float pitchSpeed,
                    boolean flagA, boolean flagB, boolean flagC, boolean flagD, boolean flagE,
                    float suspicion, boolean boxHit, boolean prHit) {
        /** was: pQ 6-arg passthrough ctor (rotation, yawSpeed, pitchSpeed, flagA, flagB, flagC). */
        static PQResult passthrough(RotValue rotation, float yawSpeed, float pitchSpeed,
                                    boolean flagA, boolean flagB, boolean flagC) {
            return new PQResult(rotation, yawSpeed, pitchSpeed, flagA, flagB, flagC, false, false, 0.0f, false, false);
        }
    }

    /**
     * was: pX — result of the pJ movement planner. Accessor mapping pinned by pF.fullSolve:
     * m_super()=yaw step A, m_interface()=yaw limiter, m_try()=yaw clamp lo, m_long()=yaw clamp hi,
     * m_double()=yaw step B (fed to yaw settle), m_static()=pitch step B (fed to pitch settle),
     * m_protected()=boolean latch, m_while()=boolean "planner re-derived",
     * m_const()=yaw scale, m_transient()=pitch scale.
     */
    record PXResult(float yawStepA, float yawLimiter, float yawClampLo, float yawClampHi,
                    float yawStepB, float pitchStepB, boolean latch, boolean rederived,
                    float yawScale, float pitchScale) {}

    /**
     * was: pD — early-exit decider result. Accessor mapping pinned by pF main:
     * m_while()=tookShortcut, m_super()=rotation, m_try()=yawSpeed, m_static()=pitchSpeed.
     */
    record PDEarly(boolean tookShortcut, RotValue rotation, float yawSpeed, float pitchSpeed) {}
}
