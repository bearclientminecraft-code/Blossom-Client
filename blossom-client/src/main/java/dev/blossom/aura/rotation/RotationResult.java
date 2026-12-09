package dev.blossom.aura.rotation;

/**
 * @param rotation         rotation to send to the server this tick
 * @param applyVisually    render it on the player model only (head and body, visible in F5).
 *                         Never write it into the camera rotation, so first person does not turn.
 * @param correctMovement  run RotationMath.correctMovement on the movement input (Rotation Correction)
 */
public record RotationResult(Rotation rotation, boolean applyVisually, boolean correctMovement) {
}
