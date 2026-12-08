package dev.blossom.visuals.hud;

import dev.blossom.visuals.hud.core.*;

/** Plain Java check of the pure HUD math. Run: see docs/HUD.md. Exits non-zero on failure. */
public final class HudSelfTest {
    static int fails;

    static void eq(String n, Object a, Object b) { if (!a.equals(b)) { fails++; System.out.println("FAIL " + n + ": " + a + " != " + b); } }
    static void near(String n, float a, float b) { if (Math.abs(a - b) > 1e-3f) { fails++; System.out.println("FAIL " + n + ": " + a + " != " + b); } }

    public static void main(String[] args) {
        eq("boss none", HudMath.bossBarsBottom(0, 270), 0f);
        near("boss 1", HudMath.bossBarsBottom(1, 270), 17f);
        near("boss 2", HudMath.bossBarsBottom(2, 270), 36f);
        eq("boss cap", HudMath.bossBarsDrawn(5, 60), 1);
        near("shift", HudMath.shiftBelowBoss(4f, 17f, 4f), 17f);
        near("shift none", HudMath.shiftBelowBoss(40f, 17f, 4f), 0f);
        near("shift nobar", HudMath.shiftBelowBoss(4f, 0f, 4f), 0f);
        eq("overlap", HudMath.overlapsBossX(100, 40, 480), false); // 100..140, the bar starts at 149
        eq("overlap2", HudMath.overlapsBossX(200, 60, 480), true);
        float[] h = HudMath.splitHealth(10, 4, 20); near("hp", h[0], 0.5f); near("gold", h[1], 0.2f);
        h = HudMath.splitHealth(20, 10, 20); near("hp2", h[0], 20f / 30f); near("gold2", h[1], 10f / 30f);
        h = HudMath.splitHealth(Float.NaN, 0, 20); near("nan", h[0], 0f);
        eq("time", HudMath.time(1020), "0:51");
        eq("time h", HudMath.time(20 * 3700), "1:01:40");
        float[] p = HudMath.position(0.5, 0.0, 100, 30, 480, 270); near("pos x", p[0], 190f); near("pos y", p[1], 2f);
        near("snap", HudMath.snapX(191f, 100f, 480f), 190f);
        TpsEstimator t = new TpsEstimator();
        t.onTimeUpdate(1_000_000_000L); t.onTimeUpdate(2_000_000_000L);
        near("tps 20", t.get(2_000_000_000L), 20f);
        eq("tps stale", Float.isNaN(t.get(9_000_000_000L)), true);
        t.reset(); t.onTimeUpdate(0L + 1L); t.onTimeUpdate(2_000_000_001L);
        near("tps 10", t.get(2_000_000_001L), 10f);
        SpeedMeter s = new SpeedMeter(); for (int i = 0; i < 60; i++) s.onTick(i * 0.28, 0);
        near("bps", s.get(), 5.6f);
        Smooth sm = new Smooth(); sm.update(0, 0.016f, 10); for (int i = 0; i < 200; i++) sm.update(1, 0.016f, 10);
        near("smooth", sm.get(), 1f);
        eq("mix", Integer.toHexString(HudColors.mix(0xFF000000, 0xFFFFFFFF, 0.5f)), "ff808080");
        System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
