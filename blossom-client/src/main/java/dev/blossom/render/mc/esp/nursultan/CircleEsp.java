package dev.blossom.render.mc.esp.nursultan;

import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.WorldRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * CIRCLE ("ring") Target ESP renderer. Port of Nursultan {@code game.runtime.pm}.
 *
 * <p>Original: a 61-point line circle (radius 0.6, i*6° steps) around the target at a bobbing height
 * (sin((tick + partialTick)/4.5)), drawn as three stacked line strips (lower ring at y - cos/2, main ring, main
 * ring flash) with a hue-cycled rainbow (hue = i*6 + per-point alpha 160/200 pattern) and a hurt-flash factor
 * ((1 - max((hurtTime - renderTick)/10, 0)) * 0.3 + 0.7). GL line smooth + width 2 in the original; here the
 * two-pass line strips go through the project's WorldRenderer camera-facing lines (width 2/1).
 */
public final class CircleEsp {
    private static final float RADIUS = 0.6f;          // was: pm f_static[8]
    private static final int SEGMENTS = 60;            // was: f_long[2]=60
    private static final int DEG_PER_SEG = 6;          // was: f_long[4..5]=6
    private static final float HURT_BASE = 0.7f, HURT_RANGE = 0.3f;  // f_static[4], f_static[3]
    private static final int ALPHA_DIM = 160, ALPHA_LIT = 200;       // f_while[9], f_while[10]
    private static final int HUE_BASE = 5;             // was: f_try[0]
    private static final float LINE_WIDTH = 2.0f;      // was: f_static[11]

    public void render(NursTarget target, float tickDelta, float animProgress, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || target == null) return;
        float hurt = target.hurtTime();
        // was: f2 = (1 - toRadians-clamped hurt factor) * 0.3 + 0.7
        float hurtFactor = (1.0f - Math.min(1.0f, Math.max(0f, hurt - client.player.age) / 10.0f)) * HURT_RANGE + HURT_BASE;
        float tick = client.player.age + tickDelta;
        float bob = (tick + hurtFactor) / 4.5f;          // was: (tick + f) / 4.5 with f = m_goto()
        float bobSin = (float) Math.sin(bob);
        long now = System.currentTimeMillis();

        Vec3d pos = new Vec3d(target.lerpedPos().x(), target.lerpedPos().y(), target.lerpedPos().z());
        float mainAlpha = 255.0f * animProgress;
        WorldRenderer world = RenderCore.get().world();
        NursEspColors colors = null;
        float prevX = 0, prevZ = 0, prevY = 0;
        int[] colorAt = new int[SEGMENTS + 1];
        float[] xs = new float[SEGMENTS + 1], ys = new float[SEGMENTS + 1], zs = new float[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            // was: sY.m_super(HUE_BASE, sY.m_super(i * 6), hurtFactor) — hue-cycled per point
            int argb = NursEspColors.rainbow(0xFFFF0000, HUE_BASE + i * DEG_PER_SEG, hurtFactor);
            colorAt[i] = argb;
            float ang = (float) Math.toRadians(i * DEG_PER_SEG);
            xs[i] = (float) (pos.x + RADIUS * Math.cos(ang));
            zs[i] = (float) (pos.z + RADIUS * Math.sin(ang));
            ys[i] = (float) (pos.y + bobHeight(bobSin));
        }
        // 1st strip: lower ring at y - cos/2 (dim alpha), 2nd: main ring (per-point alpha pattern), 3rd: flash
        float lowAlpha = Math.min(1f, ALPHA_DIM / 255f) * animProgress;
        float litAlpha = Math.min(1f, ALPHA_LIT / 255f) * animProgress;
        for (int i = 1; i <= SEGMENTS; i++) {
            int cA = NursEspColors.withAlpha(colorAt[i - 1] & 0xFFFFFF, lowAlpha);
            int cB = NursEspColors.withAlpha(colorAt[i] & 0xFFFFFF, lowAlpha);
            world.line(xs[i - 1], ys[i - 1] - bobCos(bobSin) / 2.0f, zs[i - 1],
                xs[i], ys[i] - bobCos(bobSin) / 2.0f, zs[i], cA, cB, LINE_WIDTH, true);
            int litA = i % DEG_PER_SEG == 0 ? ALPHA_DIM : ALPHA_LIT;   // was: i % 6 == 0 ? 160 : 200
            int dA = NursEspColors.withAlpha(colorAt[i - 1] & 0xFFFFFF, litAlpha * (litA / 200f));
            int dB = NursEspColors.withAlpha(colorAt[i] & 0xFFFFFF, litAlpha * (litA / 200f));
            world.line(xs[i - 1], ys[i - 1], zs[i - 1], xs[i], ys[i], zs[i], dA, dB, LINE_WIDTH, true);
            int fA = NursEspColors.withAlpha(colorAt[i - 1] & 0xFFFFFF, Math.min(1f, 255f / 255f) * animProgress);
            int fB = NursEspColors.withAlpha(colorAt[i] & 0xFFFFFF, Math.min(1f, 255f / 255f) * animProgress);
            world.line(xs[i - 1], ys[i - 1], zs[i - 1], xs[i], ys[i], zs[i], fA, fB, 1.0f, true);
        }
    }

    private float bobHeight(float bobSin) {
        return bobSin * 0.5f;   // was: d2 - (f7 / f_static[9]=2) — main ring lifted by cos/2
    }

    private float bobCos(float bobSin) {
        return (float) Math.cos(Math.asin(bobSin)) * 0.5f;
    }
}
