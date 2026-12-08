package dev.blossom.visuals.hud.core;

/** Layout, boss bar, health and time math. Pure functions. Coordinates are scaled GUI pixels, Y grows downward. */
public final class HudMath {
    private HudMath() {}

    public static float clamp(float v, float lo, float hi) { return hi < lo ? lo : Math.max(lo, Math.min(hi, v)); }

    /**
     * How many boss bars vanilla draws. Mirrors the vanilla loop (ASSUMPTION from memory of BossBarHud.render):
     * first bar at y=12, step 19, stops once y >= scaledHeight / 3.
     */
    public static int bossBarsDrawn(int count, int screenH) {
        int y = 12, n = 0;
        for (int i = 0; i < count; i++) {
            n++;
            y += 19;
            if (y >= screenH / 3) break;
        }
        return n;
    }

    /** Bottom edge (Y) of the lowest drawn boss bar (bar is 5 px tall), 0 if none. */
    public static float bossBarsBottom(int count, int screenH) {
        if (count <= 0) return 0f;
        return 12f + 19f * (bossBarsDrawn(count, screenH) - 1) + 5f;
    }

    /** Boss bar texture is 182 px wide and centered. */
    public static boolean overlapsBossX(float x, float w, float screenW) {
        float c = screenW / 2f;
        return x < c + 91f && x + w > c - 91f;
    }

    /** Extra Y needed so an element whose top is {@code top} sits {@code gap} below the boss bars. 0 if no bars or already below. */
    public static float shiftBelowBoss(float top, float bossBottom, float gap) {
        if (bossBottom <= 0f) return 0f;
        return Math.max(0f, bossBottom + gap - top);
    }

    /** Element center X fraction and top Y fraction -> top-left pixels, kept inside the screen. */
    public static float[] position(double fx, double fy, float w, float h, float sw, float sh) {
        float x = (float) (fx * sw - w / 2f);
        float y = (float) (fy * sh);
        return new float[] { clamp(x, 2f, sw - w - 2f), clamp(y, 2f, sh - h - 2f) };
    }

    public static double[] toFractions(float x, float y, float w, float sw, float sh) {
        return new double[] { (x + w / 2f) / sw, y / sh };
    }

    /** Snaps the element's horizontal center to the screen center within 4 px. */
    public static float snapX(float x, float w, float sw) {
        return Math.abs(x + w / 2f - sw / 2f) < 4f ? sw / 2f - w / 2f : x;
    }

    /** Fractions of the bar: {normal health, absorption}. Absorption (gold hearts) extends the total if health + absorption exceeds max. */
    public static float[] splitHealth(float health, float absorption, float max) {
        if (!Float.isFinite(health) || !Float.isFinite(absorption) || !Float.isFinite(max) || max <= 0f) return new float[] { 0f, 0f };
        float h = Math.max(0f, health), a = Math.max(0f, absorption);
        float total = Math.max(max, h + a);
        return new float[] { Math.min(1f, h / total), Math.min(1f, a / total) };
    }

    /** m:ss, or h:mm:ss from 1 hour. */
    public static String time(int ticks) {
        int s = Math.max(0, ticks) / 20;
        if (s >= 3600) return (s / 3600) + ":" + two((s / 60) % 60) + ":" + two(s % 60);
        return (s / 60) + ":" + two(s % 60);
    }

    private static String two(int v) { return v < 10 ? "0" + v : Integer.toString(v); }
}
