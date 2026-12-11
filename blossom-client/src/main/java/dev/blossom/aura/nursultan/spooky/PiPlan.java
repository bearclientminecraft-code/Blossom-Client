package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Planner result record. Port of Nursultan {@code game.runtime.pi}.
 * Component order is pinned by the original {@code ObjectMethods.bootstrap} record name:
 * {@code rotation;currentHardRaycast;serverHardRaycast;urgentCatchup;holdPitch;detachedAim;overshootAim;pullbackFlick;yawError;pitchError;distance}.
 */
// was: pi
public record PiPlan(
    RotValue rotation,
    boolean currentHardRaycast,
    boolean serverHardRaycast,
    boolean urgentCatchup,
    boolean holdPitch,
    boolean detachedAim,
    boolean overshootAim,
    boolean pullbackFlick,
    float yawError,
    float pitchError,
    double distance
) {}
