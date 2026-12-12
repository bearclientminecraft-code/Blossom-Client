package dev.blossom.render.mc.esp;

import dev.blossom.render.mc.WorldLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Port of Nursultan's three Target ESP renderers: Circle (pm), Spirits (pY) and Square (pT). All use the additive blend
 * (SRC_ALPHA, ONE) without depth test, like the original. {@code anim} is the 0..1 show/hide factor of the original
 * animation object (jl); {@code theme} is the client accent color (sY.m_while()).
 *
 * <p>Deviations: the original's GL line strip of width 2 px is drawn as camera-facing ribbons of {@link #LINE_WIDTH} blocks;
 * billboards are built from the camera's right/up vectors instead of multiplying the camera quaternion into the matrix
 * stack (same result, independent of what the world-pass matrix contains). ASSUMED mappings: the Circle clock is
 * {@code player.age}; hurt time is {@code LivingEntity.hurtTime}; the frame delta of Spirits is measured with nanoTime.
 * UNVERIFIED yarn names for 1.21.11: {@code Camera.getRotation}, {@code Entity.lastRenderX/Y/Z}, {@code LivingEntity.hurtTime},
 * {@code VertexConsumer.texture(float,float)}.
 */
public final class NursultanTargetEsp {
    public static final Identifier GLOW = Identifier.of("blossom_render", "textures/world/glow.png");
    public static final Identifier TARGET = Identifier.of("blossom_render", "textures/world/target.png");

    private static final float LINE_WIDTH = 0.01f;

    private double spiritAngle;   // pY.f_super[0], radians, kept in [0, 360)
    private long lastNanos;

    public void reset() { spiritAngle = 0.0; lastNanos = 0L; }

    public void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera, LivingEntity e, float partial,
                       String style, float anim, int theme) {
        if (e == null || anim <= 0f) return;
        MinecraftClient client = MinecraftClient.getInstance();
        Matrix4f m = matrices.peek().getPositionMatrix();
        float dx = (float) (MathHelper.lerp((double) partial, e.lastRenderX, e.getX()) - camera.x);
        float dy = (float) (MathHelper.lerp((double) partial, e.lastRenderY, e.getY()) - camera.y);
        float dz = (float) (MathHelper.lerp((double) partial, e.lastRenderZ, e.getZ()) - camera.z);
        long now = System.currentTimeMillis();
        float hurt = Math.max(((float) e.hurtTime - partial) / 10.0f * (float) Math.PI, 0.0f);
        switch (style) {
            case "circle" -> circle(consumers, m, client, e, partial, anim, theme, now, dx, dy, dz, hurt);
            case "spirits" -> spirits(consumers, m, client, anim, theme, now, dx, dy, dz, hurt);
            case "square" -> square(consumers, m, client, e, anim, theme, now, dx, dy, dz, hurt);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ Circle (pm)

    private void circle(VertexConsumerProvider consumers, Matrix4f m, MinecraftClient client, LivingEntity e, float partial,
                        float anim, int theme, long now, float dx, float dy, float dz, float hurt) {
        float scale = (1.0f - dev.blossom.aura.nursultan.NMath.sin(hurt)) * 0.3f + 0.7f;
        int age = client.player != null ? client.player.age : 0;
        float t = ((float) age + partial) / 4.5f;
        float s = dev.blossom.aura.nursultan.NMath.sin(t), c = dev.blossom.aura.nursultan.NMath.cos(t);
        double ringY = dy + (double) (((s + 1.0f) / 2.0f) * e.getHeight());
        VertexConsumer vc = consumers.getBuffer(WorldLayers.ADD_COLOR);
        float radius = 0.6f;
        float[] px = new float[61], pz = new float[61];
        int[] col = new int[61];
        for (int i = 0; i <= 60; i++) {
            col[i] = NColor.lerpRgb(NColor.RED, NColor.themeWave(now, (float) (i * 30), theme), scale);
            double r = (double) ((float) (i * 6) * 0.017453292f);
            px[i] = (float) (dx + (double) radius * Math.cos(r));
            pz[i] = (float) (dz + (double) radius * Math.sin(r));
        }
        float yTail = (float) (ringY - (double) (c / 2.0f)), yRing = (float) ringY;
        for (int i = 0; i < 60; i++) {   // triangle strip (tail_i, ring_i, tail_i+1, ring_i+1) as one quad per step
            int t0 = NColor.withAlpha(col[i], 0), t1 = NColor.withAlpha(col[i + 1], 0);
            int r0 = NColor.withAlpha(col[i], (int) ((float) ((i % 2 != 0) ? 200 : 160) * anim));
            int r1 = NColor.withAlpha(col[i + 1], (int) ((float) (((i + 1) % 2 != 0) ? 200 : 160) * anim));
            vc.vertex(m, px[i], yTail, pz[i]).color(t0);
            vc.vertex(m, px[i], yRing, pz[i]).color(r0);
            vc.vertex(m, px[i + 1], yRing, pz[i + 1]).color(r1);
            vc.vertex(m, px[i + 1], yTail, pz[i + 1]).color(t1);
        }
        int lineAlpha = (int) (255.0f * anim);
        for (int i = 0; i < 60; i++) {   // the 2 px line strip, as ribbons lying flat in the ring plane
            ribbon(vc, m, px[i], yRing, pz[i], px[i + 1], yRing, pz[i + 1],
                NColor.withAlpha(col[i], lineAlpha), NColor.withAlpha(col[i + 1], lineAlpha));
        }
    }

    /** A camera-independent flat ribbon (the ring lies in a horizontal plane, so a vertical offset gives it width). */
    private static void ribbon(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, int ca, int cb) {
        float h = LINE_WIDTH * 0.5f;
        vc.vertex(m, ax, ay - h, az).color(ca);
        vc.vertex(m, ax, ay + h, az).color(ca);
        vc.vertex(m, bx, by + h, bz).color(cb);
        vc.vertex(m, bx, by - h, bz).color(cb);
    }

    // ------------------------------------------------------------------ Spirits (pY)

    private void spirits(VertexConsumerProvider consumers, Matrix4f m, MinecraftClient client, float anim, int theme, long now,
                         float dx, float dy, float dz, float hurt) {
        float scale = (1.0f - dev.blossom.aura.nursultan.NMath.sin(hurt)) * 0.5f + 0.5f;
        long nanos = System.nanoTime();
        long frameMs = lastNanos == 0L ? 0L : Math.min((nanos - lastNanos) / 1_000_000L, 250L);
        lastNanos = nanos;
        spiritAngle = (spiritAngle + (double) ((float) (5L * frameMs) / (1000.0f * scale))) % 360.0;

        Vector3f right = new Vector3f(1f, 0f, 0f), up = new Vector3f(0f, 1f, 0f);
        Camera cam = client.gameRenderer.getCamera();
        right.rotate(cam.getRotation());
        up.rotate(cam.getRotation());
        int color = NColor.withAlpha(NColor.lerpRgb(NColor.RED, theme, scale), (int) (255.0f * anim));
        VertexConsumer vc = consumers.getBuffer(WorldLayers.addTex(GLOW));
        for (int i = 0; i < 9; i++) {
            for (int j = 0; j < 12; j++) {
                double a = spiritAngle + (double) ((float) j * 0.1f);
                int sq = (int) Math.pow((double) i, 2.0);
                double x = dx + 0.8 * Math.sin(a + (double) sq);
                double y = (dy + 0.5) + 0.3 * Math.sin(spiritAngle + (double) ((float) j * 0.2f)) + (double) (0.2f * (float) i);
                double z = dz + 0.8 * Math.cos(a - (double) sq);
                float k = (0.005f + (float) j / 2000.0f) * anim;
                float half = 25.0f * k;   // sprite quad is -25..+25 model units (the byte table holds 231 == -25 signed)
                billboard(vc, m, (float) x, (float) y, (float) z, right, up, half, 0f, new int[] {color, color, color, color});
            }
        }
    }

    // ------------------------------------------------------------------ Square (pT)

    private void square(VertexConsumerProvider consumers, Matrix4f m, MinecraftClient client, LivingEntity e, float anim,
                        int theme, long now, float dx, float dy, float dz, float hurt) {
        float spin = dev.blossom.aura.nursultan.NMath.sin(((float) (now % 5000L) / 5000.0f) * 3.1415927f * 2.0f);
        float scale = (1.0f - dev.blossom.aura.nursultan.NMath.sin(hurt)) * 0.3f + 0.7f;
        float half = 1.28f * scale * (0.5f * (2.0f - anim));
        float yCenter = dy + e.getHeight() * 0.6f;
        Vector3f right = new Vector3f(1f, 0f, 0f), up = new Vector3f(0f, 1f, 0f);
        Camera cam = client.gameRenderer.getCamera();
        right.rotate(cam.getRotation());
        up.rotate(cam.getRotation());
        int alpha = (int) (255.0f * anim);
        int[] corners = new int[4];
        float[] hues = {0f, 90f, 180f, 270f};
        for (int i = 0; i < 4; i++) {
            corners[i] = NColor.withAlpha(NColor.lerpRgb(NColor.RED, NColor.themeWave(now, hues[i], theme), scale), alpha);
        }
        VertexConsumer vc = consumers.getBuffer(WorldLayers.addTex(TARGET));
        float angle = (float) Math.toRadians(spin * 360.0f);   // rotation about the view axis, Z in the original matrix stack
        for (int pass = 0; pass < 2; pass++) {   // the original draws the quad twice (doubles the additive brightness)
            billboard(vc, m, dx, yCenter, dz, right, up, half, angle, corners);
        }
    }

    /**
     * One camera-facing quad. Corner order, UVs and colors follow the original: (-h,+h) uv(0,1), (+h,+h) uv(1,1),
     * (+h,-h) uv(1,0), (-h,-h) uv(0,0); {@code angle} rotates the corners about the view axis.
     */
    private static void billboard(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, Vector3f right, Vector3f up,
                                  float half, float angle, int[] colors) {
        float cs = (float) Math.cos(angle), sn = (float) Math.sin(angle);
        float[][] corner = {{-half, half}, {half, half}, {half, -half}, {-half, -half}};
        float[][] uv = {{0f, 1f}, {1f, 1f}, {1f, 0f}, {0f, 0f}};
        for (int i = 0; i < 4; i++) {
            float x = corner[i][0] * cs - corner[i][1] * sn;
            float y = corner[i][0] * sn + corner[i][1] * cs;
            vc.vertex(m, cx + right.x * x + up.x * y, cy + right.y * x + up.y * y, cz + right.z * x + up.z * y)
                .texture(uv[i][0], uv[i][1]).color(colors[i]);
        }
    }
}
