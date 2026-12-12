package dev.blossom.movement;

/**
 * Pure math for the Entity Speed boost (no Minecraft types, checked by {@code SpeedSelfTest}).
 * Units: velocity in blocks per tick, yaw in degrees (Minecraft convention: yaw 0 looks along +Z, yaw 90 along -X).
 * Every number that decides how much a server-side anticheat tolerates (per-entity boost, cap, ramp) is a setting
 * and is UNCALIBRATED: nothing here was measured against a real Grim build.
 */
public final class EntitySpeedMath {
    private EntitySpeedMath() {}

    /** Horizontal vector (X, Z). */
    public record Horizontal(double x, double z) {
        public static final Horizontal ZERO = new Horizontal(0, 0);

        public boolean isZero() { return x == 0 && z == 0; }
    }

    /**
     * Unit vector of the movement the keys ask for, in world space. Forward = (-sin yaw, cos yaw), left = (cos yaw, sin yaw).
     * Opposite keys cancel; no input or a non-finite yaw gives {@link Horizontal#ZERO}.
     */
    public static Horizontal inputDirection(double yawDeg, boolean forward, boolean back, boolean left, boolean right) {
        if (!Double.isFinite(yawDeg)) return Horizontal.ZERO;
        int f = (forward ? 1 : 0) - (back ? 1 : 0);
        int l = (left ? 1 : 0) - (right ? 1 : 0);
        if (f == 0 && l == 0) return Horizontal.ZERO;
        double rad = Math.toRadians(yawDeg);
        double sin = Math.sin(rad), cos = Math.cos(rad);
        double x = -sin * f + cos * l;
        double z = cos * f + sin * l;
        double len = Math.hypot(x, z);
        if (!(len > 1.0e-9)) return Horizontal.ZERO;
        return new Horizontal(x / len, z / len);
    }

    /** Grim v1: boost grows linearly with the number of overlapped entities, up to {@code maxEntities}. */
    public static double v1Boost(int count, double perEntity, int maxEntities) {
        if (count <= 0 || maxEntities <= 0 || !(perEntity > 0) || !Double.isFinite(perEntity)) return 0;
        return perEntity * Math.min(count, maxEntities);
    }

    /**
     * Grim v2: the boost ramps in over {@code rampTicks} ticks after the overlap starts and grows with the square root of
     * the entity count, so a crowd adds less per entity than the first one.
     * @param ramp ticks the overlap has lasted, counting the current one (see {@link #nextRamp})
     */
    public static double v2Boost(int count, double perEntity, int maxEntities, int ramp, int rampTicks) {
        int n = Math.min(count, maxEntities);
        if (n <= 0 || ramp <= 0 || !(perEntity > 0) || !Double.isFinite(perEntity)) return 0;
        double k = rampTicks <= 1 ? 1.0 : Math.min(1.0, (double) ramp / rampTicks);
        return perEntity * Math.sqrt(n) * k;
    }

    /** Overlap duration counter: +1 per overlapping tick up to {@code rampTicks}, back to 0 on the first tick without overlap. */
    public static int nextRamp(int ramp, boolean overlapping, int rampTicks) {
        return overlapping ? Math.min(Math.max(ramp, 0) + 1, Math.max(1, rampTicks)) : 0;
    }

    /**
     * Adds {@code dir * boost} to the horizontal velocity and limits the result to {@code maxSpeed}. A velocity that is
     * already at or above {@code maxSpeed} is returned unchanged (the boost never slows you down and never adds on top
     * of the cap). Invalid input returns the velocity unchanged.
     */
    public static Horizontal applyBoost(double vx, double vz, Horizontal dir, double boost, double maxSpeed) {
        Horizontal same = new Horizontal(vx, vz);
        if (!Double.isFinite(vx) || !Double.isFinite(vz) || dir == null || dir.isZero()) return same;
        if (!(boost > 0) || !Double.isFinite(boost) || !(maxSpeed > 0) || !Double.isFinite(maxSpeed)) return same;
        if (Math.hypot(vx, vz) >= maxSpeed) return same;
        double nx = vx + dir.x() * boost;
        double nz = vz + dir.z() * boost;
        double len = Math.hypot(nx, nz);
        if (len > maxSpeed) {
            double s = maxSpeed / len;
            nx *= s;
            nz *= s;
        }
        return new Horizontal(nx, nz);
    }
}
