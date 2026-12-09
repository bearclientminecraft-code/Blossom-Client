package dev.blossom.aura.rotation;

import java.util.Random;

/**
 * Picks where inside the target's hitbox to aim. With jitter 0 it is always the box center;
 * with jitter 1 it drifts smoothly between random spots across the whole box (with a small edge margin).
 * The spot is re-rolled every few ticks and eased toward, so the aim point never teleports.
 */
public final class AimPointPicker {
    public record AimPoint(double x, double y, double z) {
    }

    private static final int REROLL_MIN_TICKS = 6;   // uncalibrated
    private static final int REROLL_EXTRA_TICKS = 10; // uncalibrated: interval is 6..15 ticks
    private static final double DRIFT = 0.25;         // share of the way to the new spot per tick
    private static final double EDGE_MARGIN = 0.9;    // keeps points off the very edge of the box

    private final Random rng;
    private final double[] offset = new double[3];
    private final double[] goal = new double[3];
    private int ticksLeft;
    private int lastTargetId = Integer.MIN_VALUE;

    public AimPointPicker(Random rng) {
        this.rng = rng;
    }

    /** Call once per tick. Returns null when the box is invalid. */
    public AimPoint pick(int targetId, double minX, double minY, double minZ,
                         double maxX, double maxY, double maxZ, float jitter) {
        if (!(Double.isFinite(minX) && Double.isFinite(minY) && Double.isFinite(minZ)
                && Double.isFinite(maxX) && Double.isFinite(maxY) && Double.isFinite(maxZ))
                || maxX < minX || maxY < minY || maxZ < minZ) {
            return null;
        }
        float j = Float.isFinite(jitter) ? Math.max(0f, Math.min(1f, jitter)) : 0f;

        if (targetId != lastTargetId) {
            reset();
            lastTargetId = targetId;
        }

        if (j > 0f) {
            if (ticksLeft-- <= 0) {
                for (int i = 0; i < 3; i++) {
                    goal[i] = rng.nextDouble() * 2.0 - 1.0;
                }
                ticksLeft = REROLL_MIN_TICKS + rng.nextInt(REROLL_EXTRA_TICKS);
            }
            for (int i = 0; i < 3; i++) {
                offset[i] += (goal[i] - offset[i]) * DRIFT;
            }
        }

        double k = j * EDGE_MARGIN * 0.5;
        return new AimPoint(
                (minX + maxX) * 0.5 + offset[0] * (maxX - minX) * k,
                (minY + maxY) * 0.5 + offset[1] * (maxY - minY) * k,
                (minZ + maxZ) * 0.5 + offset[2] * (maxZ - minZ) * k);
    }

    public void reset() {
        for (int i = 0; i < 3; i++) {
            offset[i] = 0.0;
            goal[i] = 0.0;
        }
        ticksLeft = 0;
        lastTargetId = Integer.MIN_VALUE;
    }
}
