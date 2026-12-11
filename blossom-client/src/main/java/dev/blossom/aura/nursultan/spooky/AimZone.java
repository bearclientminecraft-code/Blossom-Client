package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.NursRng;

/** Aim zone on the target body. Port of Nursultan {@code game.runtime.pI}. */
public enum AimZone {
    MID_CHEST,
    UPPER_CHEST,
    SHOULDER,
    HEAD_LINE;

    /**
     * was: pI.m_super(Wj) — pick a random zone; when it equals this one, take the next ordinal
     * (wrapping) instead. {@code intInclusive(0, values.length - 1)} was
     * {@code Wj.m_super(false, values.length - true)}.
     */
    public AimZone next(NursRng rng) {
        AimZone[] values = AimZone.values();
        AimZone pick = values[rng.intInclusive(0, values.length - 1)];
        return pick == this ? values[(ordinal() + 1) % values.length] : pick;
    }
}
