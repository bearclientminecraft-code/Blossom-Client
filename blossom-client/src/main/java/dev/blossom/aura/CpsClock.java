package dev.blossom.aura;

import java.util.Random;

/**
 * Click scheduler for the 1.8 attack mode: one click every 1/cps seconds, with cps drawn uniformly from [min, max] for
 * every interval. The next click is scheduled from the previous scheduled time (not from "now"), so the average rate
 * stays at the requested CPS even though the game can only click once per 50 ms tick. Pure, no Minecraft.
 */
public final class CpsClock {
    private final Random rng;
    private long nextAt;
    private boolean armed;

    public CpsClock(Random rng) { this.rng = rng; }

    /** True when a click is allowed now (also true before the first click after a reset). */
    public boolean due(long nowNanos) { return !armed || nowNanos >= nextAt; }

    /** True when the next click falls within {@code windowNanos} from now (used to start the rotation a little early). */
    public boolean dueWithin(long nowNanos, long windowNanos) { return !armed || nowNanos + windowNanos >= nextAt; }

    /** Call right after a click was made. Non-finite or non-positive CPS values are treated as 1. */
    public void clicked(long nowNanos, double cpsMin, double cpsMax) {
        double a = sane(cpsMin), b = sane(cpsMax);
        double lo = Math.min(a, b), hi = Math.max(a, b);
        double cps = lo + rng.nextDouble() * (hi - lo);
        long interval = (long) (1_000_000_000.0 / cps);
        long base = armed ? nextAt : nowNanos;
        nextAt = Math.max(base + interval, nowNanos);
        armed = true;
    }

    public void reset() { armed = false; nextAt = 0L; }

    private static double sane(double v) { return Double.isFinite(v) && v >= 1.0 ? v : 1.0; }
}
