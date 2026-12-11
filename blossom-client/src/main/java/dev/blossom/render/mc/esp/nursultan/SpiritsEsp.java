package dev.blossom.render.mc.esp.nursultan;

import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.WorldRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * SPIRITS ("ghosts") Target ESP renderer. Port of Nursultan {@code game.runtime.pY}.
 *
 * <p>Original: 3 spirits × 12 glow layers of textured billboards (glow.png, UV region 231..281 of a 231px
 * square), orbiting at radius 0.8, height 0.5 + 0.3·sin(clock + j·0.2) + 0.2·i, layer angle
 * clock + j·0.1 with an i² twist, layer alpha (0.005 + j/2000)·anim, rainbow tint + white flash
 * (255·anim). Clock advances by 360·5ms / (1000·hurtFactor) per frame — faster spin when the target was hurt.
 *
 * <p>The billboards draw the real glow.png through the textured world path (see WorldRenderer.texturedQuad);
 * the whole 0..1 UV is used (the shipped glow.png is itself one soft circular mask, so the region of the
 * original atlas maps 1:1 to the full image). Orbit math, sizes, layer count, alpha ramp and colors are the
 * original ones (the previous procedural disc-fan substitution is removed).
 */
public final class SpiritsEsp {
    private static final int SPIRITS = 3;            // was: pY f_long[2] (byte 3)
    private static final int LAYERS = 12;            // was: f_long[1]=12
    private static final float ORBIT = 0.8f;         // was: f_protected[7]
    private static final float BASE_Y = 0.5f;        // was: f_protected[8]
    private static final float Y_WAVE = 0.3f;        // was: f_static[2]
    private static final float Y_STEP = 0.2f;        // was: f_protected[10]
    private static final float LAYER_ANGLE_STEP = 0.1f;  // was: f_protected[6]
    private static final float CLOCK_SPEED = 5L;     // was: f_double[0]=5
    private static final float CLOCK_DIV = 1000.0f;  // was: f_protected[5]
    private static final float ALPHA_BASE = 0.005f;  // was: f_protected[11]
    private static final float ALPHA_STEP = 1f / 2000f;  // was: j / f_protected[12]=2000

    private double clock;   // was: pY.f_super[0] (Double)

    public void reset() {
        clock = 0.0;
    }

    public void render(NursTarget target, float tickDelta, float animProgress, float hurtFactor, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || target == null) return;
        // was: clock += 360 * 5 / (1000 * hurtFactor) per frame
        clock = (clock + (double) (360.0f * CLOCK_SPEED / (CLOCK_DIV * hurtFactor))) % 360.0;

        Vec3d pos = new Vec3d(target.lerpedPos().x(), target.lerpedPos().y(), target.lerpedPos().z());
        WorldRenderer world = RenderCore.get().world();
        int rainbow = NursEspColors.rainbow(0xFFFF0000, NursEspColors.hueStep(client.player.age), hurtFactor);
        int flash = NursEspColors.mixWhite(rainbow, Math.min(1f, 255f / 255f) * animProgress);

        // camera-facing basis for the billboards
        Vec3d toCam = new Vec3d(camera.x - pos.x, 0, camera.z - pos.z);
        if (toCam.lengthSquared() < 1.0E-6) toCam = new Vec3d(1, 0, 0);
        toCam = toCam.normalize();
        Vec3d right = new Vec3d(-toCam.z, 0, toCam.x);
        Vec3d up = new Vec3d(0, 1, 0);

        for (int i = 0; i < SPIRITS; i++) {
            int twist = (int) Math.pow(i, 2);
            for (int j = 0; j < LAYERS; j++) {
                double angle = clock + (double) (j * LAYER_ANGLE_STEP);
                float radius = ORBIT;
                float height = BASE_Y + Y_WAVE * (float) Math.sin(clock + (double) (j * Y_STEP * 0.1f))
                    + Y_STEP * i;
                // was: position on the orbit, billboarded to the camera
                double ox = Math.sin(angle + twist);
                double oz = Math.cos(angle - twist);
                float x = (float) (pos.x + radius * ox);
                float y = (float) (pos.y + height);
                float z = (float) (pos.z + radius * oz);
                float alpha = (ALPHA_BASE + j * ALPHA_STEP) * animProgress;
                if (alpha < 0.01f) continue;
                // real glow.png billboard (was: procedural radial-alpha disc fan, see class javadoc)
                float size = 0.32f;   // was: the 50px UV region of a 231px texture ≈ 0.216 world units scaled by f2=0.8
                NursEspQuads.billboard(world, dev.blossom.render.mc.WorldTextures.GLOW, x, y, z, right, up, size,
                    NursEspColors.withAlpha(flash, alpha), NursEspColors.withAlpha(flash, alpha),
                    NursEspColors.withAlpha(flash, alpha), NursEspColors.withAlpha(flash, alpha));
            }
        }
    }
}
