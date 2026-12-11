package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * HOLYWORLD ("holyworld"). Port of Nursultan {@code game.runtime.pb}.
 *
 * <p>Original algorithm: an internal counter is decremented each tick and reset to 2 on an attack tick
 * (f_while[0]=9 in pv-like usage; here pb resets to f_long[0]=2 — byte 2). While the counter is non-zero the
 * mode rotates: the full delta towards the aim point is normalized along its direction and limited to
 * 360°/tick (f_while[0]=f_while[1]=360.0), i.e. the step vector is scaled so |step| stays along the delta
 * direction with each component capped proportionally; GCD and the carry flag are set.
 * When the counter reaches 0 the current rotation is kept.
 */
public final class HolyWorldMode extends RotationProvider {
    private static final float SPEED_CAP = 360.0f;   // was: pb f_while[0], f_while[1]
    private static final int HOLD_TICKS = 2;         // was: pb f_long[0] (byte 2)

    private int counter;   // was: pb.f_super[0] (Integer)

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        if (counter > 0) {
            counter -= 1;
        }
        if (attacking) {
            counter = HOLD_TICKS;
        }
        if (counter == 0) {
            return ctx.realRotation();
        }
        RotValue current = ctx.currentRotation();
        RotValue delta = ctx.lookRotation(aimPoint(ctx, target, range)).subtract(current);
        float dyaw = delta.yaw;
        float dpitch = delta.pitch;
        float hyp = (float) Math.hypot(Math.abs(dyaw), Math.abs(dpitch));
        float yawCap = Math.abs(dyaw / hyp) * SPEED_CAP;
        float pitchCap = Math.abs(dpitch / hyp) * SPEED_CAP;
        return new RotValue(
            current.yaw + NursMathClamp.limit(dyaw, -yawCap, yawCap),
            current.pitch + NursMathClamp.limit(dpitch, -pitchCap, pitchCap),
            false, true, false, true);   // was: .m_super(true).m_static(true)
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: su.m_super(uy2, oRn, f_static[0]=true, f) — surface point, visibility check on
        return RotUtil.surfacePointChecked(ctx, target, range);
    }

    @Override
    public boolean engagedFlag() {
        return true;   // was: pb.m_while() → f_static[4]=true
    }

    private static final class NursMathClamp {
        static float limit(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }
    }
}
