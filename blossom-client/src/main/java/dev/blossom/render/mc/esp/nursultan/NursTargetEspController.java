package dev.blossom.render.mc.esp.nursultan;

import dev.blossom.aura.nursultan.core.BoxD;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.render.mc.RenderCore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Target ESP dispatcher + FOV circle. Port of Nursultan {@code game.runtime.az}.
 *
 * <ul>
 *   <li>{@link #renderWorld} — was: az.m_super(gB): picks the renderer by the aX mode ("ring"/"ghosts"/"rhombus"),
 *       updates the 500 ms ON/OFF animation on the current target, gates on validity + visibility of the box
 *       expanded by 0.5, then calls the renderer with (ctx, prevTarget, currentTarget, animation).</li>
 *   <li>{@link #renderFovCircle} — was: az.m_super(gV): screen-space 90-segment GL line circle, radius
 *       tan(15°)/tan(fov/2) · halfWidth, color = the Aura renderColor setting, line width 2, line smoothing.
 *       Drawn through the project's Render2D (r.line segments).</li>
 * </ul>
 */
public final class NursTargetEspController {
    public static final NursTargetEspController INSTANCE = new NursTargetEspController();

    private static final float FOV_REFERENCE_DEG = 15.0f;   // was: az f_long[1]
    private static final int SEGMENTS = 90;                 // was: f_try[1]
    private static final float LINE_WIDTH = 2.0f;           // was: f_static[3]
    private static final float BOX_EXPAND = 0.5f;           // was: f_long[3]

    public final NursEspAnimation animation = new NursEspAnimation();   // was: az.f_super[0] = new jQ(500, 1.0, jD[1])
    private final CircleEsp circle = new CircleEsp();
    private final SpiritsEsp spirits = new SpiritsEsp();
    private final SquareEsp square = new SquareEsp();

    private NursTarget lastValid;   // was: az.f_super[3]

    /** was: az.m_super(gB) — world-space pass. */
    public void renderWorld(String mode, NursTarget current, float tickDelta, Vec3d camera,
                            java.util.function.BiFunction<MinecraftClient, NursTarget, Boolean> visible) {
        if ("none".equals(mode)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        updateState(current);   // was: this.m_while(cur)
        if (!gate(current, client, visible)) return;
        float anim = animation.progress();
        if ("ring".equals(mode)) {
            circle.render(current, tickDelta, anim, camera);
        } else if ("ghosts".equals(mode)) {
            float hurtFactor = hurtFactor(current, client);
            spirits.render(current, tickDelta, anim, hurtFactor, camera);
        } else if ("rhombus".equals(mode)) {
            square.render(current, tickDelta, anim, camera);
        }
    }

    /** was: az.m_while(oRn) — update lastValid + animation. */
    private void updateState(NursTarget t) {
        boolean valid = t != null && t.alive();
        if (valid) {
            lastValid = t;
            animation.set(true);    // was: jl.m_super(jD[0])
        } else {
            animation.set(false);   // was: jl.m_super(jD[1])
        }
    }

    /** was: az.m_static() — lastValid != null && transition unfinished && box(expand 0.5) visible. */
    private boolean gate(NursTarget current, MinecraftClient client,
                         java.util.function.BiFunction<MinecraftClient, NursTarget, Boolean> visible) {
        if (lastValid == null) return false;
        if (animation.finished(NursEspAnimationProgress.OFF_STATE)) return false;
        BoxD box = lastValid.box().expand(BOX_EXPAND);
        return visible.apply(client, lastValid);
    }

    private float hurtFactor(NursTarget t, MinecraftClient client) {
        if (client.player == null || t == null) return 1.0f;
        // was: (1 - max((hurtTime - renderTick)/10, 0)) * 0.3 + 0.7
        return (1.0f - Math.min(1f, Math.max(0f, t.hurtTime() - client.player.age) / 10.0f)) * 0.3f + 0.7f;
    }

    /** was: az.m_super(gV) — the FOV circle, screen-space, HUD pass. */
    public void renderFovCircle(DrawContext context, dev.blossom.render.mc.Render2D r, int colorArgb) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options == null) return;
        double fov = client.options.getFov().getValue();
        // was: d2 = tan(toRadians(15)); d3 = tan(toRadians(d / 2)); d4 = d2 / d3
        double d2 = Math.tan(Math.toRadians(FOV_REFERENCE_DEG));
        double d3 = Math.tan(Math.toRadians(fov / 2.0));
        double d4 = d2 / d3;
        float w = client.getWindow().getScaledWidth();
        float h = client.getWindow().getScaledHeight();
        float cx = w / 2.0f, cy = h / 2.0f;         // was: W/4, H/4 on the doubled scaled resolution
        float radius = (float) d4 * (w / 2.0f);     // was: d4 * (W / 4) on the doubled resolution
        for (int i = 1; i <= SEGMENTS; i++) {
            double a0 = Math.PI * 2.0 * (i - 1) / SEGMENTS;   // was: OOCJ.f_static * i / 90
            double a1 = Math.PI * 2.0 * i / SEGMENTS;
            r.line(cx + radius * (float) Math.cos(a0), cy + radius * (float) Math.sin(a0),
                cx + radius * (float) Math.cos(a1), cy + radius * (float) Math.sin(a1),
                LINE_WIDTH, colorArgb);
        }
    }

    public void reset() {
        lastValid = null;
        animation.set(false);
        spirits.reset();
    }

    /** Marker for the "transition to OFF finished" check (keeps jD numeric states out of the callers). */
    private static final class NursEspAnimationProgress {
        static final int OFF_STATE = 1;
    }
}
