package dev.blossom.aura.nursultan.spooky;

/**
 * Step-shaper result record. Port of Nursultan {@code game.runtime.WC}.
 * Component order pinned by the original {@code ObjectMethods.bootstrap} name:
 * {@code yawSpeed;pitchSpeed;fastCorrection;yawOffset;pitchOffset;angularFlick}.
 *
 * <p>Producer (pN tail): {@code yawSpeed}/{@code pitchSpeed} = decel-limited shaped turns,
 * {@code fastCorrection} = snapMode || WY trigger || WP burst flag,
 * {@code yawOffset}/{@code pitchOffset}/{@code angularFlick} = the pH burst result forwarded straight through.
 */
// was: WC
public record StepOut(
    float yawSpeed,
    float pitchSpeed,
    boolean fastCorrection,
    float yawOffset,
    float pitchOffset,
    boolean angularFlick
) {}
