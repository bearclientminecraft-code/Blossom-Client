package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;

/** Checks for FlickMath (pure). main() throws on the first failure. */
public final class FlickMathSelfTest {
    private static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }

    public static void main(String[] args) {
        for (Rotation r : new Rotation[]{new Rotation(0, 0), new Rotation(35, -75), new Rotation(-170, 40), new Rotation(90, -89)}) {
            double[] v = FlickMath.dir(r);
            Rotation back = RotationMath.toTarget(0, 0, 0, v[0], v[1], v[2]);
            check(RotationMath.angleBetween(r, back) < 1e-3, "dir() and toTarget() agree for " + r);
        }
        check(FlickMath.durationMs(90, 120, 600) == 225, "90 degrees at 600 deg/s peak takes 225 ms");
        check(FlickMath.durationMs(10, 120, 600) == 120, "a short turn keeps the minimum duration");
        check(FlickMath.durationMs(Double.NaN, 120, 600) == 120 && FlickMath.durationMs(50, 120, 0) == 120, "invalid input gives the minimum");
        check(FlickMath.fireTicks(1000, 1000) == 1 && FlickMath.fireTicks(1120, 1000) == 3 && FlickMath.fireTicks(1100, 1000) == 2
            && FlickMath.fireTicks(1101, 1000) == 3 && FlickMath.fireTicks(900, 1000) == 1, "fireTicks counts ticks from the last tick, at least 1");
        check(Math.abs(FlickMath.maxStepDeg(600, 16) - 12.0) < 1e-9, "maxStepDeg: 600 deg/s over 16 ms with slack 1.25 is 12 degrees");

        Rotation a = new Rotation(35, -30), b = new Rotation(100, 10);
        check(FlickMath.sameView(FlickMath.slerp(a, b, 0), a) && FlickMath.sameView(FlickMath.slerp(a, b, 1), b), "slerp hits both ends");
        double half = RotationMath.angleBetween(a, b) / 2;
        check(Math.abs(RotationMath.angleBetween(a, FlickMath.slerp(a, b, 0.5)) - half) < 1e-3, "slerp midpoint is half the arc away");
        Rotation m = FlickMath.slerp(new Rotation(35, -88), new Rotation(215, -88), 0.5);
        check(m.pitch() < -89.9f, "the arc between two points near the pole goes through the pole, not around it");

        Rotation last = new Rotation(0, 0), target = new Rotation(170, 0);
        int frames = 0;
        for (; frames < 100 && !FlickMath.sameView(last, target); frames++) {
            Rotation next = FlickMath.step(last, target, last, 1.0, 10.0, 0.0);
            check(Math.hypot(RotationMath.wrap(next.yaw() - last.yaw()), next.pitch() - last.pitch()) <= 10.0 + 1e-3, "frame " + frames + " turns at most 10 degrees");
            check(next.yaw() >= last.yaw(), "frame " + frames + " never turns back");
            last = next;
        }
        check(frames == 17, "170 degrees at 10 degrees per frame arrives in 17 frames (got " + frames + ")");

        Rotation s = FlickMath.step(new Rotation(350, 0), new Rotation(10, 0), new Rotation(350, 0), 1.0, 100.0, 0.0);
        check(Math.abs(s.yaw() - 370f) < 1e-3, "yaw stays continuous: 350 -> 370, not 350 -> 10 the long way");

        Rotation held = FlickMath.step(new Rotation(0, -88), new Rotation(5, -88), new Rotation(0, -88), 0.5, 100.0, 0.4);
        check(Math.abs(held.yaw()) < 1e-6, "near the pole a yaw error worth under 0.4 degrees of view is not chased while flicking");
        Rotation exact = FlickMath.step(new Rotation(0, -88), new Rotation(5, -88), new Rotation(0, -88), 1.0, 100.0, 0.4);
        check(Math.abs(exact.yaw() - 5f) < 1e-3, "the final frames aim exactly");
        System.out.println("ALL OK");
    }
}
