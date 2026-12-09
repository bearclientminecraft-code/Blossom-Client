package dev.blossom.aura.rotation;

/** All values are uncalibrated defaults; tune on your server. Bind these fields to your settings UI. */
public final class AuraRotationSettings {
    public enum Mode { GRIM_SNAP, GRIM_FOCUS }

    public Mode mode = Mode.GRIM_SNAP;

    // shared by both modes
    public float rotationSpeed = 30f;       // max degrees per tick
    public float rotationSmoothing = 0.5f;  // 0 = speed cap only, higher = softer start and stop, up to 0.95
    public boolean visualRotation = true;   // show the rotation on the player model (visible in F5); the first-person camera is never turned
    public boolean rotationCorrection = true; // remap movement input to the real yaw
    public boolean gcdFix = true;           // snap steps to the mouse sensitivity grid

    // GrimAC SNAP
    public boolean returnRotation = true;
    public float returnSpeed = 25f;         // degrees per tick

    // GrimAC FOCUS
    public float focusStrength = 0.6f;      // 0..1 share of the remaining angle closed per tick
    public float targetTracking = 0.5f;     // 0..1 how much of the target's angular velocity is led
    public float focusTransition = 4f;      // ticks to ramp in; <= 0.5 means instant

    // aim point
    public float hitboxJitter = 0.3f;       // 0 = hitbox center, 1 = random spot anywhere in the hitbox

    // FOV filter (off by default)
    public boolean fovEnabled = false;
    public float fov = 180f;                // full cone angle in degrees

    public void sanitize() {
        rotationSpeed = clamp(rotationSpeed, 1f, 360f);
        rotationSmoothing = clamp(rotationSmoothing, 0f, 0.95f);
        returnSpeed = clamp(returnSpeed, 1f, 360f);
        focusStrength = clamp(focusStrength, 0.01f, 1f);
        targetTracking = clamp(targetTracking, 0f, 1f);
        focusTransition = clamp(focusTransition, 0f, 40f);
        fov = clamp(fov, 1f, 360f);
        hitboxJitter = clamp(hitboxJitter, 0f, 1f);
    }

    private static float clamp(float v, float lo, float hi) {
        if (!Float.isFinite(v)) {
            return lo;
        }
        return Math.max(lo, Math.min(hi, v));
    }
}
