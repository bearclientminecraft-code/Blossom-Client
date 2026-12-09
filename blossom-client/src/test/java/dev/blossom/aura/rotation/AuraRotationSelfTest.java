package dev.blossom.aura.rotation;


import java.util.Optional;
import java.util.Random;

public class AuraRotationSelfTest {
    static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }
    static double dist(Rotation a, Rotation b) { return Math.hypot(RotationMath.wrap(b.yaw() - a.yaw()), b.pitch() - a.pitch()); }

    public static void main(String[] a) {
        check(Math.abs(RotationMath.wrap(190f) + 170f) < 1e-4, "wrap 190 -> -170");
        Rotation t = RotationMath.toTarget(0, 0, 0, 0, 0, 5);
        check(Math.abs(t.yaw()) < 1e-4 && Math.abs(t.pitch()) < 1e-4, "target at +Z is yaw 0 pitch 0");
        check(Math.abs(RotationMath.toTarget(0, 0, 0, 5, 0, 0).yaw() + 90f) < 1e-3, "target at +X is yaw -90");

        double step = RotationMath.gcdStep(0.5);
        Rotation base = new Rotation(10f, 5f);
        Rotation q = RotationMath.quantize(base, new Rotation(47.3f, -12.9f), step);
        double ny = (q.yaw() - base.yaw()) / step, np = (q.pitch() - base.pitch()) / step;
        check(Math.abs(ny - Math.rint(ny)) < 1e-3 && Math.abs(np - Math.rint(np)) < 1e-3, "quantized delta is a multiple of the step");

        RotationMath.MoveInput m = RotationMath.correctMovement(new RotationMath.MoveInput(1, 0), 90f, 0f);
        double rx = -Math.sin(Math.toRadians(90)), rz = Math.cos(Math.toRadians(90));
        check(Math.abs(rx - (double) m.strafe()) < 1e-6 && Math.abs(rz - (double) m.forward()) < 1e-6, "correction keeps the world direction at 90 deg offset");

        // SNAP smoothness
        AuraRotationSettings s = new AuraRotationSettings();
        AuraRotationController c = new AuraRotationController(s, new Random(1));
        Rotation real = new Rotation(0f, 0f), goal = new Rotation(80f, 20f), prev = real;
        StringBuilder seq = new StringBuilder();
        double maxStep = 0, first = -1, prevStep = 0, maxJerk = 0; int arrive = -1;
        for (int i = 1; i <= 30; i++) {
            Rotation r = c.tick(real, goal, true, 0.5).get().rotation();
            double st = dist(prev, r);
            if (first < 0) first = st;
            maxStep = Math.max(maxStep, st);
            maxJerk = Math.max(maxJerk, Math.abs(st - prevStep));
            if (arrive < 0 && dist(r, goal) < 2.0) arrive = i;
            seq.append(String.format("%.1f ", st));
            prev = r; prevStep = st;
        }
        System.out.println("snap steps/tick: " + seq);
        check(maxStep <= s.rotationSpeed + 0.5, "snap never exceeds the speed cap (max " + String.format("%.1f", maxStep) + ")");
        check(first < 0.6 * maxStep, "snap eases in (first step " + String.format("%.1f", first) + ")");
        check(arrive > 0 && arrive <= 12, "snap arrives within 2 deg by tick " + arrive);

        Optional<RotationResult> r = Optional.of(null == null ? new RotationResult(prev, true, true) : null);
        int ticks = 0; double maxRet = 0; Rotation p2 = prev;
        while (r.isPresent() && ticks++ < 80) {
            r = c.tick(real, goal, false, 0.5);
            if (r.isPresent()) { maxRet = Math.max(maxRet, dist(p2, r.get().rotation())); p2 = r.get().rotation(); }
        }
        check(r.isEmpty() && ticks < 80 && maxRet <= s.returnSpeed + 0.5, "snap glides back and releases (" + ticks + " ticks, max step " + String.format("%.1f", maxRet) + ")");

        // FOCUS
        s.mode = AuraRotationSettings.Mode.GRIM_FOCUS;
        double d0 = dist(real, goal), d = d0; double fm = 0; Rotation p3 = real;
        for (int i = 0; i < 40; i++) {
            Optional<RotationResult> rr = c.tick(real, goal, false, 0.5);
            if (rr.isPresent()) { fm = Math.max(fm, dist(p3, rr.get().rotation())); p3 = rr.get().rotation(); d = dist(p3, goal); }
        }
        check(d < d0 * 0.2 && fm <= s.rotationSpeed + 0.5, "focus converges smoothly (" + String.format("%.1f -> %.1f", d0, d) + ")");
        Optional<RotationResult> rr = Optional.of(new RotationResult(p3, true, true));
        for (int i = 0; i < 80 && rr.isPresent(); i++) rr = c.tick(real, null, false, 0.5);
        check(rr.isEmpty(), "focus releases after target loss");

        // FOV
        s.fovEnabled = true; s.fov = 90f; c.reset();
        check(c.tick(real, new Rotation(120f, 0f), true, 0.5).isEmpty(), "target outside FOV is ignored");
        check(c.tick(real, new Rotation(30f, 0f), true, 0.5).isPresent(), "target inside FOV is used");

        // Jitter hitbox
        AimPointPicker pk = new AimPointPicker(new Random(7));
        AimPointPicker.AimPoint z = pk.pick(1, 0, 0, 0, 0.6, 1.8, 0.6, 0f);
        check(z.x() == 0.3 && z.y() == 0.9 && z.z() == 0.3, "jitter 0 is the exact hitbox center");
        pk.reset();
        boolean inside = true; double minX = 9, maxX = -9, maxMove = 0; AimPointPicker.AimPoint pp = null;
        for (int i = 0; i < 400; i++) {
            AimPointPicker.AimPoint p = pk.pick(1, 0, 0, 0, 0.6, 1.8, 0.6, 1f);
            inside &= p.x() >= 0 && p.x() <= 0.6 && p.y() >= 0 && p.y() <= 1.8 && p.z() >= 0 && p.z() <= 0.6;
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            if (pp != null) maxMove = Math.max(maxMove, Math.abs(p.y() - pp.y()));
            pp = p;
        }
        check(inside, "jitter 1 always stays inside the hitbox");
        check(maxX - minX > 0.3, "jitter 1 covers most of the box width (" + String.format("%.2f", maxX - minX) + " of 0.6)");
        check(maxMove < 0.25 * 1.8, "aim point drifts, no teleporting (max vertical move " + String.format("%.2f", maxMove) + ")");
        check(c.aimRotation(5, 0, 1.6, 0, -0.3, 0, 3.7, 0.3, 1.8, 4.3) != null, "controller.aimRotation returns a rotation");
    }
}
