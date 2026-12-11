package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursVec3;
import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Detached hold-point driver result. Port of the {@code game.runtime.po} record referenced by pe
 * (constructor order {@code (OOjo point, cg rotation, boolean detachedAim, boolean pullbackFlick)}).
 * HOLDING produces {@code (true, false)}, UNWIND {@code (true, true)}; the static idle factory
 * {@code po.m_super(point, rot)} produces {@code (false, false)}.
 */
// was: po
public record HoldResult(NursVec3 point, RotValue rotation, boolean specialA, boolean specialB) {

    /** was: po.m_super(OOjo, cg) — idle result (detachedAim=false, pullbackFlick=false). */
    public static HoldResult point(NursVec3 point, RotValue rotation) {
        return new HoldResult(point, rotation, false, false);
    }
}
