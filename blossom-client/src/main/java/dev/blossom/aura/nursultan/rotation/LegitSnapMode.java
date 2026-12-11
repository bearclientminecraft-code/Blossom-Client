package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * LEGIT_SNAP ("legitSnap"). Port of Nursultan {@code game.runtime.pV}.
 *
 * <p>Original algorithm (constants: f_static[0]=30.0 angle threshold, f_while[0]=false ray-check flag,
 * f_while[1]=true GCD): the player must be able to attack (yY.mt() check via the wrapper at index 54) or the
 * module must be attacking. Computes the full delta; if |delta| (hypot) > 30° keep the current rotation.
 * If a ray along the current (clamped) rotation already reaches the target within range — keep the current
 * rotation. Otherwise apply the full delta with GCD on.
 */
public final class LegitSnapMode extends RotationProvider {
    private static final double MAX_DELTA = 30.0;   // was: pV f_static[0]

    @Override
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range) {
        // was: !((yY)uy.f_while[54]).mt() && !bl → keep; mt() = gliding (crit-block); port: cannotAttackNow
        if (ctx.game.cannotAttackNow(ctx.player) && !attacking) {
            return noRotation(ctx, range);
        }
        RotValue delta = ctx.lookRotation(aimPoint(ctx, target, range)).subtract(ctx.currentRotation());
        if (Math.hypot(delta.yaw, delta.pitch) > MAX_DELTA) {
            return noRotation(ctx, range);
        }
        // was: fW.m_super(uy2, oRn, cW.m_while().m_try(), f, f_while[0]=false) != null → keep
        if (RotUtil.rayReaches(ctx, target, ctx.currentRotation().clamped(), range, false)) {
            return noRotation(ctx, range);
        }
        // was: cW.m_while().m_super(cg2).m_static(f_while[1]=true)
        return ctx.currentRotation().add(delta).withGcd();
    }

    @Override
    public NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range) {
        // was: su.m_super(uy2, oRn, f) — surface point, visibility per throughWalls
        return RotUtil.surfacePoint(ctx, target, range);
    }
}
