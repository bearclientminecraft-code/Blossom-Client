package dev.blossom.aura.nursultan.rotation;

/** Read-only view of the Aura settings the rotation modes consume. Backed by the module layer. */
public interface AuraSettingsReader {
    boolean enabled();
    float attackRadius();
    float detectionRadius();
    float yawSpeed();
    float yawSpeedClamp();
    float randomStrength();
    boolean rotatePitch();
    float pitchSpeed();
    float pitchSpeedClamp();
    boolean normalizeInput();
    boolean snapOnHit();
    boolean attackThroughWalls();
}
