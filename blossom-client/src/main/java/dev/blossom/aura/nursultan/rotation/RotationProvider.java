package dev.blossom.aura.nursultan.rotation;

import dev.blossom.aura.nursultan.core.GameAccess;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Base class of the seven rotation modes. Port of Nursultan {@code game.runtime.pj}.
 */
public abstract class RotationProvider {
    /** was: pj.m_super(uy, ORn, boolean, float) — compute this tick's rotation result. */
    public abstract RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range);

    /** was: pj.m_super(uy, ORn, boolean, float, cg) — five-arg entry; the base delegates to the four-arg
     *  (Spooky overrides it with the previous rotation). */
    public RotValue compute(NursCtx ctx, NursTarget target, boolean attacking, float range, RotValue previous) {
        return compute(ctx, target, attacking, range);
    }

    /** was: pj.m_while(uy, ORn, float) — aim point for the target. */
    public abstract NursVec3 aimPoint(NursCtx ctx, NursTarget target, float range);

    /** was: pj.m_while() — mode flag read by the module (ghost-body toggle gate in the original). */
    public boolean engagedFlag() { return false; }

    /** was: pj.m_super(uy, ORn, float) — per-tick mode update without a computed rotation. */
    public void onTick(NursCtx ctx, NursTarget target, float range) {}

    /** was: the pj mode reset path (pg.m_super(uy, f) reset branch) — clears mode-internal state; the base has none. */
    public void reset() {}

    /** was: pj.m_super(uy, float) — default result: the current real rotation (cW.m_super()). */
    protected RotValue noRotation(NursCtx ctx, float range) {
        return ctx.realRotation();
    }
}
