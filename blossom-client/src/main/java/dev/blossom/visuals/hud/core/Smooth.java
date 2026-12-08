package dev.blossom.visuals.hud.core;

/** Frame-rate independent exponential smoothing. Pure, no Minecraft. */
public final class Smooth {
    private float value;
    private boolean init;

    public float get() { return value; }

    public void snap(float v) { value = v; init = true; }

    /** Moves toward {@code target}; {@code speed} is 1/seconds (10 reaches ~63% in 0.1 s). First call snaps. */
    public float update(float target, float dtSec, float speed) {
        if (!init) { value = target; init = true; return value; }
        float dt = Math.max(0f, Math.min(dtSec, 0.25f));
        float k = 1f - (float) Math.exp(-Math.max(0f, speed) * dt);
        value += (target - value) * k;
        if (Math.abs(target - value) < 0.002f) value = target;
        return value;
    }
}
