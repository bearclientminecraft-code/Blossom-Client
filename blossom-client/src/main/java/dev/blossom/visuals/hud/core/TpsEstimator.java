package dev.blossom.visuals.hud.core;

/**
 * Client side TPS estimate from the arrival interval of world time update packets.
 * ASSUMPTION: the server sends one every 20 ticks (vanilla and Paper do). A server with another cadence gives a wrong number.
 */
public final class TpsEstimator {
    private long lastNs = -1;
    private long lastValidNs = -1;
    private float tps = Float.NaN;

    public void onTimeUpdate(long nowNs) {
        if (lastNs > 0) {
            double dtMs = (nowNs - lastNs) / 1_000_000.0;
            if (dtMs >= 50.0 && dtMs <= 10_000.0) {
                float inst = (float) Math.min(20.0, 20_000.0 / dtMs);
                tps = Float.isNaN(tps) ? inst : tps * 0.6f + inst * 0.4f;
                lastValidNs = nowNs;
            }
        }
        lastNs = nowNs;
    }

    /** NaN when there is no fresh estimate (no packet for 5 s or none yet). */
    public float get(long nowNs) {
        if (Float.isNaN(tps) || lastValidNs < 0 || nowNs - lastValidNs > 5_000_000_000L) return Float.NaN;
        return tps;
    }

    public void reset() { lastNs = -1; lastValidNs = -1; tps = Float.NaN; }
}
