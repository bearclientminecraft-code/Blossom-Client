package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * FUNTIME_SNAP ("funtimeSnap"). Port of Nursultan {@code game.runtime.pv}.
 *
 * <p>Original algorithm: an internal counter (reset to 9 on attack, decremented each tick) holds the snap
 * alive. On an attack tick: apply the full delta (GCD + flagC set) and reset the counter to 9. Otherwise,
 * while the counter is > 8... the else-branch runs while counter <= 8: drift yaw by
 * wrapDegrees(referenceYaw - curYaw) + oscillation(t)*17 limited to random(30..50), pitch by
 * oscillation(t)*4 + clamp(deltaPitch, -2, +2). If the module's snap boolean (AttackAura.f_static[1]) is set,
 * yaw jumps by oscillation(t)*17 at pitch -90 (look straight down), the flag is cleared and flagC set.
 */
public final class FuntimeSnapMode extends RotationProvider {
    private static final int SNAP_HOLD = 9;          // was: pv f_while[0]
    private static final int DRIFT_LIMIT = 8;        // was: f_while[1]
    private static final float OSC_YAW = 17.0f;      // was: f_transient[1], f_transient[3]
    private static final float DRIFT_MIN = 30.0f;    // was: f_transient[4]
    private static final float DRIFT_MAX = 50.0f;    // was: f_transient[5]
    private static final float OSC_PITCH = 4.0f;     // was: f_transient[6]
    private static final float PITCH_CLAMP_NEG = -2.0f;  // was: f_transient[7]
    private static final float PITCH_CLAMP_POS = 2.0f;   // was: f_transient[8]
    private static final float DOWN_PITCH = -90.0f;      // was: f_transient[0]
    private static final double BOX_EXPAND = 0.2;        // was: f_long[0]

    private int counter;   // was: pv.f_super[0] (Integer)
    /** Module-level flag, was: AttackAura.f_static[1] (set by the module, cleared here). */
    public boolean moduleSnapFlag;

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        RotValue current = ctx.currentRotation();
        RotValue delta = ctx.lookRotation(aimPoint(ctx, target, range)).subtract(current);
        if (counter > 0) counter -= 1;
        if (attacking) {
            counter = SNAP_HOLD;
            return current.add(delta).withGcd().withFlagC();   // was: .m_static(true).m_super(true)
        }
        int hurtLike = (int) ctx.player.fallDistance();        // was: (Integer)((yY)uy.f_while[54]).f_double[39]
        float referenceYaw = counter == 0 ? ctx.realRotation().yaw : current.yaw;
        if (moduleSnapFlag) {
            // was: new cg(curYaw, -90).m_super(OOCJ.m_super(n)*17, 0); AttackAura.f_static[1] = false
            moduleSnapFlag = false;
            return new RotValue(current.yaw, DOWN_PITCH).add(oscillation(hurtLike) * OSC_YAW, 0.0f).withFlagC();
        }
        if (counter <= DRIFT_LIMIT) {
            float dyaw = NursMath.wrapDegrees(referenceYaw - current.yaw) + oscillation(hurtLike) * OSC_YAW;
            float limit = NursRng.uniformLocal(DRIFT_MIN, DRIFT_MAX);
            float dpitch = oscillation(hurtLike) * OSC_PITCH
                + NursMath.clamp(delta.pitch, PITCH_CLAMP_NEG, PITCH_CLAMP_POS);
            current = current.add(NursMath.clamp(dyaw, -limit, limit), dpitch);
        }
        return current.withFlagC();   // was: cg2.m_super(f_try[5]=true)
    }

    /**
     * was: OOCJ.m_super(float) / OOCJ.m_while(float) applied to the integer from the player wrapper.
     * These are the MathHelper sin/cos lookups; the exact oscillation source (t*0.018 class) is the standard
     * MathHelper.sin(time) usage — port uses the wrapped time-based oscillation below.
     */
    private static float oscillation(int seed) {
        return (float) Math.sin(seed * 0.018);
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: su.m_super(uy, oRn, f, box -> box.m_while(0.2)) — surface point, box expanded 0.2
        return ctx.game.surfaceAimPoint(ctx.player, target, !ctx.settings.attackThroughWalls(), range,
            BOX_EXPAND, ctx.currentRotation());
    }
}
