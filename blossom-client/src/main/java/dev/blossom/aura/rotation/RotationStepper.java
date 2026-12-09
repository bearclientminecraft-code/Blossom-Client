package dev.blossom.aura.rotation;

/** Moves a rotation toward a goal with a speed cap and inertia, so starts and stops are eased. */
final class RotationStepper {
    private float lastYaw;
    private float lastPitch;

    /**
     * @param factor  share of the remaining angle wanted this tick (0..1)
     * @param maxStep cap in degrees per tick
     * @param inertia 0 = no easing, closer to 1 = the previous step dominates
     * @param accel   cap on how much the step vector may change from one tick to the next, degrees per tick
     */
    Rotation step(Rotation cur, Rotation goal, float factor, float maxStep, float inertia, float accel) {
        float dy = RotationMath.wrap(goal.yaw() - cur.yaw());
        float dp = goal.pitch() - cur.pitch();

        float wy = dy * factor;
        float wp = dp * factor;
        double wl = Math.hypot(wy, wp);
        if (wl > maxStep && wl > 0.0) {
            float k = (float) (maxStep / wl);
            wy *= k;
            wp *= k;
        }

        float sy = wy + (lastYaw - wy) * inertia;
        float sp = wp + (lastPitch - wp) * inertia;

        float ay = sy - lastYaw;
        float ap = sp - lastPitch;
        double al = Math.hypot(ay, ap);
        if (al > accel && al > 0.0) {
            float k = (float) (accel / al);
            sy = lastYaw + ay * k;
            sp = lastPitch + ap * k;
        }

        double rem = Math.hypot(dy, dp);
        double len = Math.hypot(sy, sp);
        if (len > rem && len > 0.0) {
            float k = (float) (rem / len);
            sy *= k;
            sp *= k;
        }
        lastYaw = sy;
        lastPitch = sp;
        return new Rotation(cur.yaw() + sy, RotationMath.clampPitch(cur.pitch() + sp));
    }

    /** Acceleration cap for a speed cap and the Rotation Smoothing setting (uncalibrated curve). */
    static float accelFor(float maxStep, float smoothing) {
        float soft = 1f - smoothing;
        return maxStep * (0.15f + 0.85f * soft * soft);
    }

    void reset() {
        lastYaw = 0f;
        lastPitch = 0f;
    }
}
