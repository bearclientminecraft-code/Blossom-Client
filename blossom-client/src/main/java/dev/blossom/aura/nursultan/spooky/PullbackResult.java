package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursVec3;

/**
 * Lightweight special-result of the pullback-hold planner (pS) and the detached hold driver (pe).
 * Port of Nursultan {@code game.runtime.pn} (record name pinned: {@code point;detached;pullback}).
 *
 * <p>Producer semantics:
 * <ul>
 *   <li>{@code (aim, false, true)}  = hold-freeze</li>
 *   <li>{@code (lerped, true, false)} = track detached point</li>
 *   <li>{@code (aim, true, true)}   = release / catch-up</li>
 *   <li>{@code (x, false, false)}   = idle</li>
 * </ul>
 */
// was: pn
public record PullbackResult(NursVec3 point, boolean detached, boolean pullback) {

    /** was: pn(OOjo, boolean) — two-arg convenience, pullback defaults to false. */
    public static PullbackResult of(NursVec3 point, boolean detached) {
        return new PullbackResult(point, detached, false);
    }

    /** Canonical do-nothing result (same style as pZ.m_long()). */
    public static PullbackResult noOp() {
        return new PullbackResult(NursVec3.ZERO, false, false);
    }
}
