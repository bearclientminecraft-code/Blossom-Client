package dev.blossom.visuals.hud.core;

/** Horizontal speed in blocks per second from per-tick positions. */
public final class SpeedMeter {
    private double lx, lz;
    private boolean has;
    private float bps;

    /** Call once per client tick (20 Hz). Jumps over 10 blocks per tick (teleport) are ignored. */
    public void onTick(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) { reset(); return; }
        if (has) {
            double d = Math.hypot(x - lx, z - lz);
            if (d <= 10.0) bps += ((float) (d * 20.0) - bps) * 0.25f;
        }
        lx = x; lz = z; has = true;
    }

    public float get() { return bps; }

    public void reset() { has = false; bps = 0f; }
}
