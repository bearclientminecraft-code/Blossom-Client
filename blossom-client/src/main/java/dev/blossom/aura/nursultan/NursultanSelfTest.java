package dev.blossom.aura.nursultan;

import dev.blossom.render.mc.esp.NColor;

import java.util.Random;

/** Pure-math checks, no game needed: java dev.blossom.aura.nursultan.NursultanSelfTest */
public final class NursultanSelfTest {
    private static int fails;

    static final class Fake implements NContext {
        NRot player = new NRot(0f, 0f), server = new NRot(0f, 0f);
        int since = 5; long tick = 0; int age = 7; boolean elytra; float cooldown = 1f;
        boolean wall; boolean rayHit; Random rnd = new Random(1);
        NVec eye = new NVec(0, 1.62, 0);
        NBox box = new NBox(-0.3, 0, 4.7, 0.3, 1.8, 5.3);
        public NRot playerRotation() { return player; }
        public NRot serverRotation() { return server; }
        public int ticksSinceAttack() { return since; }
        public long globalTick() { return tick; }
        public int playerAge() { return age; }
        public boolean fallFlying() { return elytra; }
        public float attackCooldown(float a) { return cooldown; }
        public NVec eye() { return eye; }
        public NVec targetEye() { return new NVec(0, 1.62, 5); }
        public NVec targetPos() { return new NVec(0, 0, 5); }
        public NBox targetBox() { return box; }
        public boolean blockBetween(NVec a, NVec b) { return wall; }
        public boolean throughWalls() { return false; }
        public boolean rayHitsTarget(NRot r, double range) { return rayHit; }
        public double gaussian() { return rnd.nextGaussian(); }
        public float randomFloat(float a, float b) { return a + rnd.nextFloat() * (b - a); }
    }

    static void check(boolean ok, String what) { if (!ok) { fails++; System.out.println("FAIL: " + what); } else System.out.println("ok:   " + what); }
    static boolean near(float a, float b, float eps) { return Math.abs(a - b) <= eps; }

    public static void main(String[] a) {
        Fake c = new Fake();
        NRot r = NAim.rotationTo(new NVec(0, 0, 0), new NVec(0, 0, 5));
        check(near(r.yaw(), 0f, 1e-3f) && near(r.pitch(), 0f, 1e-3f), "target due +Z gives yaw 0 pitch 0");
        r = NAim.rotationTo(new NVec(0, 0, 0), new NVec(-5, 0, 0));
        check(near(r.yaw(), 90f, 1e-3f), "target at -X gives yaw 90 (Minecraft convention)");
        check(near(NMath.wrapDegrees(190f), -170f, 1e-4f) && near(NMath.wrapDegrees(-190f), 170f, 1e-4f), "wrapDegrees");
        check(near(NMath.sin(1f), (float) Math.sin(1.0), 2e-4f) && near(NMath.cos(1f), (float) Math.cos(1.0), 2e-4f), "table sin/cos match Math within 2e-4");
        float snapped = NGcd.snap(10f, 10.37f, 0.5);
        double step = NGcd.step(0.5);
        check(Math.abs(((snapped - 10f) / step) - Math.rint((snapped - 10f) / step)) < 1e-3, "GCD snap lands on a sensitivity step multiple");

        NVec p = NAim.pick(c, 0.01, true, 6f);
        check(p.distSq(c.eye) < 36.0 && p.z() >= 4.69 && p.z() <= 5.31, "picker returns a point inside range on the box");
        c.wall = true;
        check(NAim.pick(c, 0.01, true, 6f).equals(c.targetEye()), "all points blocked -> fallback is target eye");
        check(!NAim.pick(c, 0.01, false, 6f).equals(c.targetEye()), "visibility check off ignores walls");
        c.wall = false;
        check(NAim.pick(c, 0.01, true, 3f).equals(c.targetEye()), "out of range -> fallback");

        // Grim
        GrimMode g = new GrimMode();
        check(g.rotate(c, false, 6f) == c.server, "Grim idles (server rotation) when ticks>1 and no attack");
        NRot ga = g.rotate(c, true, 6f);
        check(ga.gcd() && Math.abs(ga.yaw()) < 10f, "Grim attack: aims at target, gcd flag set");
        c.since = 1; NRot gn = g.rotate(c, false, 6f);
        check(near(gn.yaw(), 10f, 1e-4f) && near(gn.pitch(), 10f, 1e-4f), "Grim non-attack: +10/+10 when pitch <= 0");
        c.player = new NRot(0f, 5f); gn = g.rotate(c, false, 6f);
        check(near(gn.pitch(), 5f - 10f, 1e-4f), "Grim non-attack: -10 pitch when pitch > 0");
        c.player = new NRot(0f, 0f); c.since = 5;

        // HolyWorld
        HolyWorldMode h = new HolyWorldMode();
        check(h.rotate(c, false, 6f) == c.server, "HolyWorld idle at counter 0");
        NRot h1 = h.rotate(c, true, 6f);
        check(h1.gcd() && h1.flag4(), "HolyWorld attack sets flags");
        check(h.rotate(c, false, 6f) != c.server && h.rotate(c, false, 6f) == c.server, "HolyWorld stays active exactly 2 ticks after attack");

        // Legit
        LegitSettings s = new LegitSettings() {
            public boolean snapOnHit() { return false; } public boolean normalizeInput() { return true; }
            public float yawSpeed() { return 0.9f; } public float yawSpeedClamp() { return 20f; }
            public float randomStrength() { return 0f; } public boolean rotatePitch() { return true; }
            public float pitchSpeed() { return 0.05f; } public float pitchSpeedClamp() { return 2f; }
        };
        c.player = new NRot(90f, 0f);
        NRot l = new LegitMode(s).rotate(c, false, 6f);
        check(near(l.yaw(), 90f - 20f, 1e-3f) || l.yaw() < 90f, "Legit moves toward target at most the yaw clamp (20)");
        check(Math.abs(l.yaw() - 90f) <= 20.001f, "Legit step bounded by yawSpeedClamp");

        // Legit Snap
        LegitSnapMode ls = new LegitSnapMode();
        check(ls.rotate(c, false, 6f) == c.server, "LegitSnap idle without elytra/attack");
        c.player = new NRot(10f, 0f); c.server = new NRot(10f, 0f);
        NRot lsr = ls.rotate(c, true, 6f);
        check(lsr.gcd() && near(lsr.yaw(), 0f, 0.5f), "LegitSnap attack snaps onto target");
        c.player = new NRot(100f, 0f); c.server = c.player;
        check(ls.rotate(c, true, 6f) == c.server, "LegitSnap refuses deltas above 30 degrees");
        c.player = new NRot(10f, 0f); c.rayHit = true;
        check(ls.rotate(c, true, 6f) == c.server, "LegitSnap idles when already looking at target");
        c.rayHit = false;

        // Funtime
        FuntimeSnapMode f = new FuntimeSnapMode();
        c.player = new NRot(0f, 0f); c.server = new NRot(0f, 0f);
        NRot fa = f.rotate(c, true, 6f);
        check(fa.gcd() && fa.flag4(), "Funtime attack: gcd + flag4");
        NRot fj = f.rotate(c, false, 6f);
        check(!fj.gcd() && fj.flag4() && Math.abs(fj.yaw()) <= 50f, "Funtime jitter window active after attack, yaw within 50");
        f.requestPitchReset();
        NRot fr = f.rotate(c, false, 6f);
        check(near(fr.pitch(), -90f, 1e-4f) && near(fr.yaw(), NMath.sin(7f) * 17f, 1e-3f), "Funtime pitch reset uses -90 and sin(age)*17");

        // Matrix
        c.player = new NRot(60f, 0f);
        NRot m = new MatrixMode().rotate(c, true, 6f);
        double moved = Math.hypot(NMath.wrapDegrees(m.yaw() - 60f), m.pitch());
        check(moved <= 45.001 && m.yaw() < 60f, "Matrix attack moves toward target at most 45 degrees");

        check(!new SpookyMode().available(), "Spooky reports unavailable");
        check(NRotationType.values().length == 7 && NRotationType.SPOOKY.ordinal() == 4, "seven modes in original ordinal order");
        // ESP color helpers (sY)
        check(NColor.lerpRgb(NColor.RED, 0xFF0000FF, 0f) == 0xFFFF0000 && NColor.lerpRgb(NColor.RED, 0xFF0000FF, 1f) == 0xFF0000FF, "lerpRgb endpoints");
        check(NColor.lerpRgb(NColor.RED, 0xFF0000FF, 5f) == 0xFF0000FF, "lerpRgb clamps t");
        check(NColor.withAlpha(0xFF123456, 0) == 0x00123456 && NColor.withAlpha(0xFF123456, 999) == 0xFF123456, "withAlpha clamps");
        check(NColor.brighter(0xFF800000, 0.8f) == NColor.argb(255, 160, 0, 0), "brighter(0.8) divides channels by 0.8");
        int w0 = NColor.wave(0L, 4, 0, 0xFFFF0000, 0xFF0000FF), w1 = NColor.wave(4L * 180, 4, 0, 0xFFFF0000, 0xFF0000FF);
        check(w0 == 0xFFFF0000 && NColor.alpha(w1) == 255, "wave starts on the first color, keeps alpha");
        check(NColor.lerpHsb(0xFF336699, 0xFF336699, 0.5f) == 0xFF336699, "HSB lerp of equal colors is identity");
        System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
        if (fails != 0) System.exit(1);
    }
}
