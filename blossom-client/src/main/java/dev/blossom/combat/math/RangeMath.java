package dev.blossom.combat.math;

/** Range limits with separate horizontal and vertical parts. Pure, no Minecraft. */
public final class RangeMath {
    private RangeMath() {}

    /** 1 up to {@code full}, smooth fade, 0 from {@code gone} on (and for non-finite input). */
    public static float fade(double distance, double full, double gone) {
        if (!Double.isFinite(distance)) return 0f;
        double t = Math.max(0.0, Math.min(1.0, (Math.abs(distance) - full) / Math.max(0.001, gone - full)));
        return (float) (1.0 - t * t * (3.0 - 2.0 * t));
    }
}
