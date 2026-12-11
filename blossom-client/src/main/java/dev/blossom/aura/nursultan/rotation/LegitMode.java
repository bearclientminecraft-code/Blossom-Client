package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursRng;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * LEGIT ("legit"). Port of Nursultan {@code game.runtime.pG}.
 *
 * <p>Original algorithm: aim point = target position (lerped, m_this(1.0)). On an attack tick with
 * snapOnHit — apply the full delta (GCD when normalizeInput). Otherwise: yaw steps by the clamped delta
 * (±yawSpeedClamp) scaled by yawSpeed lerp, pitch likewise (only when rotatePitch), both with a gaussian
 * jitter of randomStrength added, again stepped at most yawSpeed/pitchSpeed per axis; GCD when
 * normalizeInput.
 */
public final class LegitMode extends RotationProvider {
    private final NursRng rng = new NursRng();

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        RotValue delta = ctx.lookRotation(aimPoint(ctx, target, range)).subtract(ctx.currentRotation());
        boolean snap = ctx.settings.snapOnHit();       // was: attackAura.j()
        boolean normalize = ctx.settings.normalizeInput();   // was: attackAura.B()
        if (snap && attacking) {
            RotValue step = ctx.currentRotation().add(delta);
            // was: if (B()) cg3 = cg3.m_static(f_super[0]=true)
            if (normalize) step.gcd = true;
            return step;
        }
        float yawSpeed = ctx.settings.yawSpeed();            // was: m_final? no: K() → f_protected[235]=9 → yawSpeed
        float pitchSpeed = ctx.settings.pitchSpeed();        // was: m_for() → f_protected[239]=13 → pitchSpeed
        float randomStrength = ctx.settings.randomStrength();// was: m_break()
        float yawClamp = ctx.settings.yawSpeedClamp();       // was: m_final() → f_protected[236]=10 → yawSpeedClamp
        float pitchClamp = ctx.settings.pitchSpeedClamp();   // was: m_int() → f_protected[240]=14 → pitchSpeedClamp
        float jitter = NursRng.gaussian(randomStrength);     // was: ThreadLocalRandom gaussian * randomStrength

        float curYaw = ctx.currentRotation().yaw;
        float curPitch = ctx.currentRotation().pitch;
        // was: f8 = OOCJ.m_const(yawSpeed, curYaw, curYaw + clamp(deltaYaw, -yawClamp, +yawClamp))
        float targetYaw = curYaw + NursMath.clamp(NursMath.wrapDegrees(delta.yaw), -yawClamp, yawClamp);
        float steppedYaw = NursMath.lerp(yawSpeed, curYaw, targetYaw);
        float yaw = stepTowards(curYaw, steppedYaw, yawClamp) + jitter;

        float pitch = curPitch;
        if (ctx.settings.rotatePitch()) {   // was: m_catch()
            float targetPitch = curPitch + NursMath.clamp(delta.pitch, -pitchClamp, pitchClamp);
            float steppedPitch = NursMath.lerp(pitchSpeed, curPitch, targetPitch);
            pitch = stepTowards(curPitch, steppedPitch, pitchClamp) + jitter;
        }
        RotValue result = new RotValue(yaw, pitch);
        if (normalize) result.gcd = true;   // was: cg4.m_static(f_super[1]=true)
        return result;
    }

    /** was: pG.m_super(float,float,float) — move {@code from} towards {@code to} by at most {@code max}. */
    private static float stepTowards(float from, float to, float max) {
        float diff = from - to;
        float abs = Math.abs(diff);
        float step = Math.min(abs, max);
        return from + (diff >= 0.0f ? -step : step);
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: oRn.m_this(f_while[0]=1.0f) — target lerped position
        return target.lerpedPos();
    }
}
