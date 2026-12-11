package dev.blossom.aura.nursultan;

/** Snapshot of the AttackAura settings, ported 1:1 from the Nursultan module (defaults included). */
public record AuraSettings(
    boolean enabled,
    String targets,             // RE: "players"|"mobs"|"villagers"|"invisibles"|"naked"
    String priorityBy,          // Rf: "distance"|"health"|"fov"|"armor"|"all"
    String aimType,             // ar: "grimVulcan"|"holyworld"|"matrixVulcan"|"legit"|"spooky"|"legitSnap"|"funtimeSnap"
    String movementCorrection,  // ay: "free"|"follow"|"focused"
    String showTarget,          // aX: "ring"|"ghosts"|"rhombus"|"none"
    String sprint,              // aQ: "legit"|"funtime"|"fast"
    String dontAttackIf,        // aN: "openContainer"|"elytraFlying"|"usingFood"
    String bypassThroughWalls,  // aw: "none"|"funtime"|"reallyworld"
    float attackRadius,         // 3.0 (2.5..6.0 step 0.1)
    float detectionRadius,      // 1.0 (0..3.0 step 0.1)
    float yawSpeed,             // 0.9 (0.1..0.9 step 0.05) — LEGIT only
    float yawSpeedClamp,        // 20 (10..40 step 5) — LEGIT only
    float randomStrength,       // 1.0 (0..3 step 0.1) — LEGIT only
    boolean rotatePitch,        // false
    float pitchSpeed,           // 0.05 (0.01..0.2 step 0.01) — LEGIT only
    float pitchSpeedClamp,      // 2 (1..10 step 1) — LEGIT only
    boolean normalizeInput,     // true
    boolean snapOnHit,          // false
    boolean showFov,            // true
    int renderColor,            // ARGB, default white (SH setting value 255 in the original)
    boolean attackOnlyWithWeapon,   // false
    boolean attackCritsOnly,        // true
    boolean onlyWhileSpaceHolding,  // false
    boolean increaseCritAccuracy,   // false (packet-hold fake lag; needs a network hook — stored, see module docs)
    boolean attackThroughWalls,     // false
    boolean autoBreakEnemyShield    // true
) implements dev.blossom.aura.nursultan.rotation.AuraSettingsReader {
    @Override public boolean enabled() { return enabled; }
    @Override public float attackRadius() { return attackRadius; }
    @Override public float detectionRadius() { return detectionRadius; }
    @Override public float yawSpeed() { return yawSpeed; }
    @Override public float yawSpeedClamp() { return yawSpeedClamp; }
    @Override public float randomStrength() { return randomStrength; }
    @Override public boolean rotatePitch() { return rotatePitch; }
    @Override public float pitchSpeed() { return pitchSpeed; }
    @Override public float pitchSpeedClamp() { return pitchSpeedClamp; }
    @Override public boolean normalizeInput() { return normalizeInput; }
    @Override public boolean snapOnHit() { return snapOnHit; }
    @Override public boolean attackThroughWalls() { return attackThroughWalls; }
}
