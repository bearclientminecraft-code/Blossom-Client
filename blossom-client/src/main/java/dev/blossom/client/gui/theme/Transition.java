package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Easing;

/** Time-injected 0..1 progress with easing; before the first restart it reports 1 (finished). */
public final class Transition {
    private long start;
    private long duration;

    public void restart(long nowNanos, long durationNanos) {
        this.start = nowNanos;
        this.duration = Math.max(0L, durationNanos);
    }

    public float progress(long nowNanos) {
        if (duration <= 0L) return 1f;
        float t = (nowNanos - start) / (float) duration;
        if (t >= 1f) return 1f;
        if (t <= 0f) return 0f;
        return Easing.CUBIC_OUT.apply(t);
    }

    public boolean running(long nowNanos) { return duration > 0L && nowNanos - start < duration; }
}
