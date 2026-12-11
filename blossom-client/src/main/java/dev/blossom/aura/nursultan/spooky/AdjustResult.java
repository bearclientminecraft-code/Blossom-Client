package dev.blossom.aura.nursultan.spooky;

/**
 * Overshoot-flick adjuster result. Port of Nursultan {@code game.runtime.pZ}
 * (record name pinned: {@code active;yawOffset;pitchOffset;releaseAim}).
 */
// was: pZ
public record AdjustResult(boolean active, float yawOffset, float pitchOffset, boolean releaseAim) {

    /** was: pZ.m_long() — canonical all-zero no-op adjuster used whenever the hold pipeline is idle. */
    public static AdjustResult noOp() {
        return new AdjustResult(false, 0.0f, 0.0f, false);
    }
}
