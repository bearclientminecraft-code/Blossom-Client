package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotPair;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Rotation helpers. Port of Nursultan {@code game.runtime.Wo} plus the shared aim-point entries of {@code su}.
 */
public final class RotUtil {
    private RotUtil() {}

    /** was: Wo.m_super(OOjo) — rotation looking along a direction vector. */
    public static RotValue lookAt(NursVec3 dir) {
        float yaw = NursMath.wrapDegrees((float) (NursMath.atan2Deg(dir.z(), dir.x()) - 90.0));
        float pitch = (float) -NursMath.atan2Deg(dir.y(), Math.hypot(dir.x(), dir.z()));
        return new RotValue(yaw, pitch);
    }

    /** was: Wo.m_super(float,float) — wrapDegrees(b - a). */
    public static float yawDelta(float a, float b) { return NursMath.wrapDegrees(b - a); }

    /** was: su.m_super(ORn, uy, double) — nearest point of the target box (shrunk by expand) to the eye. */
    public static NursVec3 nearestBoxPoint(NursCtx ctx, NursTarget target, double expand) {
        return ctx.game.nearestBoxPoint(ctx.player, target, expand);
    }

    /**
     * was: su.m_super(uy, ORn, float) — surface aim point; visibility check when the module is not
     * attackThroughWalls; box expanded 0.01.
     */
    public static NursVec3 surfacePoint(NursCtx ctx, NursTarget target, float range) {
        boolean check = !ctx.settings.attackThroughWalls();
        return ctx.game.surfaceAimPoint(ctx.player, target, check, range, 0.01, ctx.currentRotation());
    }

    /** was: su.m_super(uy, ORn, boolean=TRUE, float) — surface point with the visibility check forced on. */
    public static NursVec3 surfacePointChecked(NursCtx ctx, NursTarget target, float range) {
        return ctx.game.surfaceAimPoint(ctx.player, target, true, range, 0.01, ctx.currentRotation());
    }

    /** was: fW.m_super(uy, ORn, rotationPair, range, boolean) — ray along the rotation reaches the target. */
    public static boolean rayReaches(NursCtx ctx, NursTarget target, RotValue rotation, double range, boolean checkBlocks) {
        return ctx.game.rayReachesTarget(ctx.player, target, new RotPair(rotation.yaw, rotation.pitch), range, checkBlocks);
    }
}
