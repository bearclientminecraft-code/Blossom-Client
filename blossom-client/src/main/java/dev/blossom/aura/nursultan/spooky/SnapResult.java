package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Snap/catch-up interpolator result. Port of the {@code game.runtime.ps} record referenced by px
 * (constructor order {@code (cg rotation, boolean overshootAim)}; the boolean lands in
 * {@code pi.overshootAim}).
 */
// was: ps
public record SnapResult(RotValue rotation, boolean locked) {}
