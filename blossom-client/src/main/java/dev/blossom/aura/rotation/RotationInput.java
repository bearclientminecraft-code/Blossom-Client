package dev.blossom.aura.rotation;

/**
 * @param playerReal  the rotation the player's own mouse produced this tick
 * @param toTarget    rotation toward the chosen aim point, or null when there is no target
 * @param attackReady true when the attack cooldown completes within the next 2-3 ticks (reach already checked).
 *                    Pass it a little early: smooth aiming needs a few ticks to arrive.
 * @param sensitivity the vanilla sensitivity option, 0..1
 */
public record RotationInput(Rotation playerReal, Rotation toTarget, boolean attackReady, double sensitivity) {
}
