package dev.blossom.combat;

import dev.blossom.combat.math.AimMath;
import dev.blossom.combat.math.AimMath.Rot;
import dev.blossom.combat.math.AimMath.V3;

/** Dependency-free checks of the aiming math. Run with {@code gradle combatSelfTest}. */
public final class CombatMathSelfTest {
    private static int failed;

    public static void main(String[] args) {
        // look vector conventions
        near("yaw0 -> +Z", AimMath.lookVector(0, 0), 0, 0, 1);
        near("yaw90 -> -X", AimMath.lookVector(90, 0), -1, 0, 0);
        near("yaw-90 -> +X", AimMath.lookVector(-90, 0), 1, 0, 0);
        near("pitch90 -> down", AimMath.lookVector(0, 90), 0, -1, 0);

        // anglesTo is the inverse of lookVector
        V3 eye = new V3(10.5, 64.62, -3.2);
        for (double x : new double[]{-4, -0.3, 0, 2.5, 7}) {
            for (double y : new double[]{-3, -0.5, 0.2, 1.4}) {
                for (double z : new double[]{-6, -1, 0.7, 3}) {
                    V3 to = eye.add(new V3(x, y, z));
                    Rot r = AimMath.anglesTo(eye, to);
                    if (r == null) continue;
                    V3 look = AimMath.lookVector(r.yaw(), r.pitch());
                    V3 dir = to.sub(eye).mul(1.0 / to.sub(eye).length());
                    if (look.sub(dir).length() > 1e-5) fail("roundtrip " + x + "," + y + "," + z + " -> " + look + " vs " + dir);
                }
            }
        }
        if (AimMath.anglesTo(eye, eye) != null) fail("coincident points must give null");
        if (AimMath.anglesTo(eye, new V3(Double.NaN, 0, 0)) != null) fail("NaN must give null");

        // mouse step: 0.5 option -> 0.15 degrees, monotonic
        eq("step@0.5", AimMath.mouseStep(0.5), 0.15, 1e-9);
        if (!(AimMath.mouseStep(0.0) < AimMath.mouseStep(0.5) && AimMath.mouseStep(0.5) < AimMath.mouseStep(1.0))) fail("step monotonic");
        eq("step clamps high", AimMath.mouseStep(5), AimMath.mouseStep(1), 1e-12);

        // snapTo: result - current is a whole number of steps, short way round, pitch clamped
        double step = AimMath.mouseStep(0.5);
        Rot cur = new Rot(175f, 10f);
        Rot snapped = AimMath.snapTo(cur, new Rot(-170f, 33.37f), step);
        float dy = AimMath.wrapDegrees(snapped.yaw() - cur.yaw());
        eq("snap yaw short way", dy, 15.0, step);
        multiple("snap yaw grid", snapped.yaw() - cur.yaw(), step);
        multiple("snap pitch grid", snapped.pitch() - cur.pitch(), step);
        if (Math.abs(AimMath.wrapDegrees(snapped.yaw() - (-170f))) > step) fail("snap yaw error larger than a step");
        Rot clamped = AimMath.snapTo(new Rot(0, 80), new Rot(0, 120), step);
        if (clamped.pitch() > 90f) fail("pitch not clamped: " + clamped.pitch());
        Rot raw = AimMath.snapTo(cur, new Rot(-170f, 33.37f), 0);
        eq("no step keeps exact pitch", raw.pitch(), 33.37, 1e-4);

        // aim point lies inside the box and is never the eye
        V3 min = new V3(0, 0, 0), max = new V3(0.6, 1.8, 0.6);
        V3 aim = AimMath.aimPoint(new V3(-2, 1.62, 0.3), min, max);
        if (!(aim.x() > 0 && aim.x() < 0.6 && aim.y() > 0 && aim.y() < 1.8 && aim.z() > 0 && aim.z() < 0.6)) fail("aim point outside box: " + aim);
        V3 inside = AimMath.aimPoint(new V3(0.3, 0.9, 0.3), min, max);
        near("eye inside central part -> center", inside, 0.3, 0.9, 0.3);

        // a ray along anglesTo(aim) always hits the box, even after quantisation
        int missed = 0;
        for (int i = 0; i < 2000; i++) {
            V3 e = new V3(-3 + (i % 17) * 0.05, 1.62 + (i % 5) * 0.1, 0.3 - (i % 11) * 0.04);
            V3 a = AimMath.aimPoint(e, min, max);
            Rot want = AimMath.anglesTo(e, a);
            Rot have = AimMath.snapTo(new Rot(30f, -10f), want, AimMath.mouseStep(1.0));
            V3 dir = AimMath.lookVector(have.yaw(), have.pitch());
            if (!AimMath.rayHitsBox(e, dir, min, max, 6.0)) missed++;
        }
        if (missed != 0) fail("snapped rays missed the box " + missed + " times");
        if (AimMath.rayHitsBox(new V3(-2, 1, 0.3), new V3(0, 0, 1), min, max, 6.0)) fail("ray beside the box must miss");
        if (AimMath.rayHitsBox(new V3(-2, 1, 0.3), new V3(1, 0, 0), min, max, 1.0)) fail("ray too short must miss");

        // aimPointNearRay: strictly inside the box, snapped ray hits, never a larger turn than the fixed chest point
        int bad = 0;
        java.util.Random rng = new java.util.Random(7);
        for (int i = 0; i < 3000; i++) {
            V3 e = new V3(-3.0 + rng.nextDouble() * 0.5, 1.4 + rng.nextDouble() * 0.5, 0.3 + (rng.nextDouble() - 0.5) * 0.6);
            Rot look0 = new Rot((float) (-90 + rng.nextDouble() * 180 - 40), (float) (rng.nextDouble() * 40 - 20));
            V3 lookDir = AimMath.lookVector(look0.yaw(), look0.pitch());
            V3 jit = new V3(rng.nextDouble() * 2 - 1, rng.nextDouble() * 2 - 1, rng.nextDouble() * 2 - 1);
            V3 a = AimMath.aimPointNearRay(e, lookDir, min, max, 0.5, jit);
            if (!(a.x() > min.x() && a.x() < max.x() && a.y() > min.y() && a.y() < max.y() && a.z() > min.z() && a.z() < max.z())) { bad++; continue; }
            Rot want = AimMath.anglesTo(e, a);
            Rot have = AimMath.snapTo(look0, want, AimMath.mouseStep(1.0));
            if (!AimMath.rayHitsBox(e, AimMath.lookVector(have.yaw(), have.pitch()), min, max, 6.0)) bad++;
        }
        if (bad != 0) fail("aimPointNearRay: " + bad + " bad results");
        // a ray already through the middle of the box needs no turn
        V3 e0 = new V3(-3, 0.9, 0.3);
        V3 straight = AimMath.aimPointNearRay(e0, new V3(1, 0, 0), min, max, 0.5, new V3(0, 0, 0));
        near("on-ray aim point", straight, straight.x(), 0.9, 0.3);

        eq("distance inside", AimMath.distanceToBox(new V3(0.3, 1, 0.3), min, max), 0, 1e-12);
        eq("distance outside", AimMath.distanceToBox(new V3(-3, 1, 0.3), min, max), 3, 1e-12);

        // FOV circle: looking straight at a point -> 0 px; known angle -> focal * tan(angle); behind -> infinity
        V3 p = eye.add(new V3(0, 0, 5));
        eq("center offset", AimMath.screenOffsetPx(eye, 0, 0, p, 540, 70), 0, 1e-6);
        double focal = 270.0 / Math.tan(Math.toRadians(35));
        V3 off = eye.add(new V3(-5 * Math.tan(Math.toRadians(10)), 0, 5)); // 10 degrees to the player's right at yaw 0
        eq("10 deg right", AimMath.screenOffsetPx(eye, 0, 0, off, 540, 70), focal * Math.tan(Math.toRadians(10)), 1e-6);
        V3 up10 = eye.add(new V3(0, 5 * Math.tan(Math.toRadians(10)), 5));
        eq("10 deg up", AimMath.screenOffsetPx(eye, 0, 0, up10, 540, 70), focal * Math.tan(Math.toRadians(10)), 1e-6);
        if (!Double.isInfinite(AimMath.screenOffsetPx(eye, 0, 0, eye.add(new V3(0, 0, -5)), 540, 70))) fail("behind camera");
        // rotating the camera onto the point brings the offset back to zero for any yaw/pitch
        Rot to = AimMath.anglesTo(eye, eye.add(new V3(3, -2, -4)));
        eq("aligned camera", AimMath.screenOffsetPx(eye, to.yaw(), to.pitch(), eye.add(new V3(3, -2, -4)), 540, 70), 0, 1e-3); // angles are floats

        if (failed > 0) {
            System.err.println("CombatMathSelfTest: " + failed + " check(s) FAILED");
            System.exit(1);
        }
        System.out.println("CombatMathSelfTest: all checks passed");
    }

    private static void multiple(String name, double value, double step) {
        double k = value / step;
        if (Math.abs(k - Math.rint(k)) > 1e-3) fail(name + ": " + value + " is not a multiple of " + step);
    }

    private static void near(String name, V3 v, double x, double y, double z) {
        if (Math.abs(v.x() - x) > 1e-9 || Math.abs(v.y() - y) > 1e-9 || Math.abs(v.z() - z) > 1e-9) fail(name + ": got " + v);
    }

    private static void eq(String name, double got, double want, double eps) {
        if (!(Math.abs(got - want) <= eps)) fail(name + ": got " + got + ", want " + want);
    }

    private static void fail(String message) {
        failed++;
        System.err.println("FAIL " + message);
    }
}
