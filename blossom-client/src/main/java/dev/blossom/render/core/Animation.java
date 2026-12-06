package dev.blossom.render.core;

/** Single float animation with retargeting from the current value. Time is injected (nanoseconds). */
public final class Animation {
    private float from, to;
    private long startNanos;
    private float durationNanos;
    private Easing easing = Easing.QUAD_OUT;

    public Animation(float initial) { this.from = initial; this.to = initial; }

    public void setTarget(float target, long now, float durationMs, Easing easing) {
        if (target == to) return;
        this.from = value(now);
        this.to = target;
        this.startNanos = now;
        this.durationNanos = Math.max(0f, durationMs) * 1_000_000f;
        this.easing = easing;
    }

    public void snap(float v) { from = v; to = v; durationNanos = 0f; }

    public float value(long now) {
        if (durationNanos <= 0f) return to;
        float t = (now - startNanos) / durationNanos;
        if (t >= 1f) return to;
        if (t <= 0f) return from;
        return from + (to - from) * easing.apply(t);
    }

    public float target() { return to; }

    public boolean running(long now) { return durationNanos > 0f && (now - startNanos) < durationNanos; }
}
