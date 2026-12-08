package dev.blossom.visuals.render;

/**
 * Animation phase in seconds that advances with a speed multiplier. Changing the speed never makes the animation jump
 * (the phase is integrated, not computed as time * speed). Wraps after one hour to keep float precision in shaders.
 */
public final class FxClock {
    private static final double WRAP = 3600.0;
    private long last = -1L;
    private double phase;

    /** Advances by the real time since the previous call times {@code speed}; returns the new phase. */
    public float advance(double speed) {
        long now = System.nanoTime();
        if (last >= 0L) {
            double dt = Math.min(0.25, (now - last) / 1e9);
            phase = (phase + dt * Math.max(0.0, speed)) % WRAP;
        }
        last = now;
        return (float) phase;
    }

    public float phase() { return (float) phase; }
}
