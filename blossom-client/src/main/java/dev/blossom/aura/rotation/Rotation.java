package dev.blossom.aura.rotation;

/** Yaw/pitch in degrees. Minecraft convention: yaw 0 = +Z, positive yaw turns toward -X; pitch +90 = straight down. */
public record Rotation(float yaw, float pitch) {
}
