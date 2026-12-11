package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * MATRIX ("matrixVulcan"). Port of Nursultan {@code game.runtime.pK}.
 *
 * <p>Original algorithm: attacking → aim at the nearest hitbox point; else at the surface point. The step
 * length is min(|delta|, 45°); when not attacking the step decays by a speed-normalized factor
 * (1 - pow(speedNorm, random(3..6))) while the remaining angle is > 3°. The step is applied along the exact
 * direction of the delta via atan2-based decomposition. GCD on.
 */
public final class MatrixMode extends RotationProvider {
    private static final double MAX_STEP = 45.0;       // was: pK f_static[0]
    private static final double KEEP_THRESHOLD = 3.0;  // was: f_static[3]
    private static final float POW_MIN = 3.0f;         // was: f_super[0] (m_volatile arg)
    private static final float POW_FROM = 3.0f;        // was: f_super[1]
    private static final float POW_TO = 6.0f;          // was: f_super[2]

    private final NursRng rng = new NursRng();

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        NursVec3 aim = attacking
            ? RotUtil.nearestBoxPoint(ctx, target, 0.01)      // was: su.m_super(oRn, uy2)
            : aimPoint(ctx, target, range);                    // was: this.m_while(...)
        RotValue to = ctx.lookRotation(aim);
        RotValue current = ctx.currentRotation();
        float dyaw = NursMath.wrapDegrees(to.yaw - current.yaw);
        float dpitch = to.pitch - current.pitch;
        double step = Math.min(Math.hypot(dpitch, dyaw), MAX_STEP);
        if (!attacking) {
            // was: this.m_super(1.0 - pow(m_volatile(3), random(3, 6)), d, 0, 3)
            double t = 1.0 - Math.pow(ctx.player.speedNorm(), rng.uniform(POW_FROM, POW_TO));
            step = lerpStep(t, step, 0.0, KEEP_THRESHOLD);
        }
        double angle = NursMath.atan2Deg(current.pitch - to.pitch, NursMath.wrapDegrees(current.yaw - to.yaw))
            * Math.PI / 180.0 - 90.0;   // was: OOCJ.f_transient (rad/deg) and f_static[4]=90
        return new RotValue(
            current.yaw + (float) (Math.sin(angle) * step),
            current.pitch + (float) (-Math.cos(angle) * step),
            false, false, false, true);   // was: .m_static(true)
    }

    /** was: pK.m_super(double,double,double,double) — lerp with a keep threshold. */
    private static double lerpStep(double t, double distance, double target, double keepBelow) {
        double v = distance + t * (target - distance);
        if (Math.abs(target - distance) < keepBelow) v = distance;
        return v;
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: su.m_super(uy2, oRn, f) — surface point, visibility per throughWalls
        return RotUtil.surfacePoint(ctx, target, range);
    }

    @Override
    public boolean engagedFlag() {
        return true;   // was: pK.m_while() → f_try[1]=true
    }
}
