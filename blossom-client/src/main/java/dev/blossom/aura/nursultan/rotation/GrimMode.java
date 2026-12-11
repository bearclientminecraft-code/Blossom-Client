package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * GRIM ("grimVulcan"). Port of Nursultan {@code game.runtime.pB}.
 *
 * <p>Original constants: when attacking — apply the full delta with GCD on; otherwise yaw drifts +10°/tick
 * (f_super[0]=10.0) and pitch steps ±10°/tick towards zero (f_super[2]=-10 / f_super[3]=+10, sign chosen by
 * the sign of the current pitch, yY.f_double[15]). The mode aborts ({@code cW.m_super()}) when the attack
 * counter (wf.m_class()) is > 0 and the module is not attacking this tick.
 */
public final class GrimMode extends RotationProvider {
    private static final float YAW_DRIFT = 10.0f;      // was: pB f_super[0]
    private static final float PITCH_TO_NEG = -10.0f;  // was: f_super[2]
    private static final float PITCH_TO_POS = 10.0f;   // was: f_super[3]
    private static final float PITCH_ZERO = 0.0f;      // was: f_super[1]

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        // was: this.m_super(uy2, bl): attack counter > 0 && !attacking → keep current rotation
        if (ctx.player.ticksSinceAttack() > 0 && !attacking) {
            return ctx.realRotation();
        }
        RotValue delta = ctx.lookRotation(aimPoint(ctx, target, range)).subtract(ctx.currentRotation());
        float dyaw = attacking ? delta.yaw : YAW_DRIFT;
        float dpitch = attacking ? delta.pitch
            : (ctx.player.pitch() > PITCH_ZERO ? PITCH_TO_NEG : PITCH_TO_POS);
        // was: cW.m_while().m_super(f2, f4) — add deltas, then m_static(true) = GCD on
        return ctx.currentRotation().add(dyaw, dpitch).withGcd();
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: su.m_super(oRn, uy2) — nearest point of the target box (expanded 0.01) to the eye
        return RotUtil.nearestBoxPoint(ctx, target, 0.01);
    }

    @Override
    public boolean engagedFlag() {
        return true;   // was: pB.m_while() → f_while[4]=true
    }
}
