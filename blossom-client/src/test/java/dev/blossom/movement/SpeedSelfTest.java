package dev.blossom.movement;

import dev.blossom.movement.EntitySpeedMath.Horizontal;

/** Dependency-free checks of {@link EntitySpeedMath}. Run: gradle speedSelfTest. Checks the math, not Grim's tolerance. */
public class SpeedSelfTest {
    static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }
    static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    public static void main(String[] args) {
        Horizontal d = EntitySpeedMath.inputDirection(0, true, false, false, false);
        check(near(d.x(), 0) && near(d.z(), 1), "yaw 0 forward looks along +Z");
        d = EntitySpeedMath.inputDirection(90, true, false, false, false);
        check(near(d.x(), -1) && near(d.z(), 0), "yaw 90 forward looks along -X");
        d = EntitySpeedMath.inputDirection(0, false, false, true, false);
        check(near(d.x(), 1) && near(d.z(), 0), "yaw 0 strafe left goes +X");
        d = EntitySpeedMath.inputDirection(0, true, false, true, false);
        check(near(Math.hypot(d.x(), d.z()), 1) && near(d.x(), d.z()), "diagonal is normalized");
        check(EntitySpeedMath.inputDirection(0, true, true, false, false).isZero(), "opposite keys cancel");
        check(EntitySpeedMath.inputDirection(0, false, false, false, false).isZero(), "no input gives zero");
        check(EntitySpeedMath.inputDirection(Double.NaN, true, false, false, false).isZero(), "NaN yaw gives zero");

        check(near(EntitySpeedMath.v1Boost(2, 0.05, 4), 0.10), "v1 linear in count");
        check(near(EntitySpeedMath.v1Boost(9, 0.05, 4), 0.20), "v1 capped at max entities");
        check(EntitySpeedMath.v1Boost(0, 0.05, 4) == 0, "v1 zero without overlap");
        check(EntitySpeedMath.v1Boost(2, Double.NaN, 4) == 0, "v1 rejects NaN");

        check(near(EntitySpeedMath.v2Boost(4, 0.05, 8, 3, 3), 0.10), "v2 full ramp uses sqrt(count)");
        check(near(EntitySpeedMath.v2Boost(4, 0.05, 8, 1, 4), 0.025), "v2 first tick of a 4-tick ramp is 1/4");
        check(EntitySpeedMath.v2Boost(4, 0.05, 8, 0, 3) == 0, "v2 zero before ramp starts");
        check(near(EntitySpeedMath.v2Boost(100, 0.05, 4, 5, 3), 0.10), "v2 capped at max entities");

        check(EntitySpeedMath.nextRamp(0, true, 3) == 1, "ramp starts at 1");
        check(EntitySpeedMath.nextRamp(3, true, 3) == 3, "ramp stops at rampTicks");
        check(EntitySpeedMath.nextRamp(3, false, 3) == 0, "ramp resets without overlap");

        Horizontal v = EntitySpeedMath.applyBoost(0.10, 0.0, new Horizontal(1, 0), 0.05, 0.45);
        check(near(v.x(), 0.15) && near(v.z(), 0), "boost adds to velocity");
        v = EntitySpeedMath.applyBoost(0.40, 0.0, new Horizontal(1, 0), 0.20, 0.45);
        check(near(v.x(), 0.45), "result is clamped to max speed");
        v = EntitySpeedMath.applyBoost(0.50, 0.0, new Horizontal(1, 0), 0.20, 0.45);
        check(near(v.x(), 0.50), "velocity above the cap is left untouched, never reduced");
        v = EntitySpeedMath.applyBoost(0.10, 0.0, Horizontal.ZERO, 0.05, 0.45);
        check(near(v.x(), 0.10), "no direction leaves velocity untouched");
        v = EntitySpeedMath.applyBoost(Double.NaN, 0.0, new Horizontal(1, 0), 0.05, 0.45);
        check(Double.isNaN(v.x()), "invalid velocity is passed through, not 'fixed'");
        System.out.println("SpeedSelfTest: all checks passed");
    }

}
