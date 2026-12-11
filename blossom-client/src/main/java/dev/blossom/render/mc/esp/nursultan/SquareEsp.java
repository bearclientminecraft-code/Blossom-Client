package dev.blossom.render.mc.esp.nursultan;

import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.WorldRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * SQUARE ("rhombus") Target ESP renderer. Port of Nursultan {@code game.runtime.pT}.
 *
 * <p>Original: a camera-billboarded textured quad (st registry index 5 = icons/world_render/target.png), rotated
 * around the vertical axis by sin((now % 5000)/5000 · 2π) · 360 degrees, positioned at target + height·0.6, half
 * size 1.28·hurtFactor·0.5·(2 − anim), drawn twice (glow layering), four vertices tinted with 4 rainbow hues at
 * 90° steps, alpha 255·anim. The target.png texture ships with the port
 * (assets/blossom_render/textures/world_render/target.png).
 *
 * <p>The sprite draws the real target.png through the textured world path (see WorldRenderer.texturedQuad) with
 * the original 4 rainbow corner tints and the double glow layering (1.0/0.92 scale). A soft halo layer behind the
 * sprite (glow.png, the same rainbow tint at lower alpha) is the Blossom-style addition that replaces the lost
 * bloom of the original renderer.
 */
public final class SquareEsp {
    private static final long SPIN_PERIOD_MS = 5000;    // was: pT f_super[0]=5000
    private static final float SPIN_DEG = 360.0f;       // was: f_transient[10]
    private static final float BASE_SIZE = 1.28f;       // was: f_transient[8]
    private static final float HEIGHT_FACTOR = 0.6f;    // was: f_transient[9]
    private static final float HURT_BASE = 0.7f, HURT_RANGE = 0.3f;  // f_transient[7], [6]
    private static final int HUE_BASE = 0xFFFF0000;     // was: f_long[0..3] all -65536

    public void render(NursTarget target, float tickDelta, float animProgress, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || target == null) return;
        long now = System.currentTimeMillis();
        // was: f = OOCJ.m_super((now % 5000) / 5000 * PI * 2) — sin oscillation
        float spin = (float) Math.sin((now % SPIN_PERIOD_MS) / (float) SPIN_PERIOD_MS * Math.PI * 2.0);
        float hurt = target.hurtTime();
        float hurtFactor = (1.0f - Math.min(1f, Math.max(0f, hurt - client.player.age) / 10.0f)) * HURT_RANGE + HURT_BASE;
        // was: f3 = 1.28 * f2 * 0.5 * (2 - anim)
        float half = BASE_SIZE * hurtFactor * 0.5f * (2.0f - animProgress);
        if (half <= 0.001f) return;

        Vec3d pos = new Vec3d(target.lerpedPos().x(), target.lerpedPos().y(), target.lerpedPos().z());
        float y = (float) (pos.y + target.height() * HEIGHT_FACTOR);

        // billboard basis rotated around Y by spin·360
        Vec3d toCam = new Vec3d(camera.x - pos.x, 0, camera.z - pos.z);
        if (toCam.lengthSquared() < 1.0E-6) toCam = new Vec3d(1, 0, 0);
        toCam = toCam.normalize();
        double rad = Math.toRadians(spin * SPIN_DEG);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double rx = toCam.x * cos - toCam.z * sin;
        double rz = toCam.x * sin + toCam.z * cos;
        Vec3d right = new Vec3d(rx, 0, rz);
        Vec3d up = new Vec3d(0, 1, 0);

        WorldRenderer world = RenderCore.get().world();
        float alpha = Math.min(1f, animProgress);
        // soft Blossom halo behind the sprite: glow.png with the same rainbow tint (was: no halo; the original
        // relied on its textured bloom pass, which this port has no equivalent of)
        int halo = NursEspColors.withAlpha(NursEspColors.rainbow(HUE_BASE, (int) ((now % 1000L) / 1000L * 360f), hurtFactor) & 0xFFFFFF, alpha * 0.45f);
        NursEspQuads.billboard(world, dev.blossom.render.mc.WorldTextures.GLOW,
            pos.x, y, pos.z, right, up, half * 1.45, halo, halo, halo, halo);
        // was: 4 rainbow vertex hues at 0/90/180/270 with the white flash, drawn twice (glow layering)
        for (int i = 0; i < 2; i++) {   // was: for (i = 0; i < 2; ++i) — glow layering, drawn twice
            float layerHalf = half * (i == 0 ? 1.0f : 0.92f);
            int cTopLeft = NursEspColors.withAlpha(NursEspColors.rainbow(HUE_BASE, 0, hurtFactor) & 0xFFFFFF, alpha);
            int cTopRight = NursEspColors.withAlpha(NursEspColors.rainbow(HUE_BASE, 90, hurtFactor) & 0xFFFFFF, alpha);
            int cBottomRight = NursEspColors.withAlpha(NursEspColors.rainbow(HUE_BASE, 180, hurtFactor) & 0xFFFFFF, alpha);
            int cBottomLeft = NursEspColors.withAlpha(NursEspColors.rainbow(HUE_BASE, 270, hurtFactor) & 0xFFFFFF, alpha);
            NursEspQuads.billboard(world, dev.blossom.render.mc.WorldTextures.TARGET,
                pos.x, y, pos.z, right, up, layerHalf, cTopLeft, cTopRight, cBottomRight, cBottomLeft);
        }
    }
}
