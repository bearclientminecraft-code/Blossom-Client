package dev.blossom.visuals.module;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.GuiLog;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ColorSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.theme.AccentPalette;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.visuals.module.AtmosphereColors.Tones;
import net.minecraft.client.gui.DrawContext;
import org.joml.Vector4f;

import java.util.List;

/**
 * Atmosphere: paints the whole world in the client's accent theme or in one custom color.
 *
 * <p>Mode Theme follows the active accent theme every frame (a theme switch recolors the world by itself); Mode Custom
 * uses Custom Color, typed as HEX or RGB. Intensity is the strength of every effect, Saturation and Brightness adjust
 * the colors before they are used, Smooth Transition glides the colors (and the fade in and out of the module) instead
 * of jumping.
 *
 * <p>Four parts, each with its own switch:
 * <ul>
 * <li><b>Sky</b>: the vanilla sky and cloud colors are blended toward the sky tone (hooks {@code atmo_sky}, {@code atmo_clouds}).</li>
 * <li><b>Lighting</b>: a translucent wash of the tone color over the 3D scene, drawn before the HUD so the HUD keeps its colors (hook {@code atmo_overlay}).</li>
 * <li><b>Horizon</b>: the fog color, which is the color of far terrain and the horizon, is blended toward the horizon tone (hook {@code fog}).</li>
 * <li><b>World</b>: a colored vignette at the screen edges (hook {@code atmo_overlay}).</li>
 * </ul>
 * Sky, fog and clouds keep the time of day: a night color takes little of the tint, so the night stays dark.
 * Fog distance is vanilla's (Custom Fog changes it); Atmosphere only recolors it.
 */
public final class AtmosphereModule {
    private static final float COLOR_RATE = 3.5f, FADE_RATE = 6f;
    private static final float FOG_STRENGTH = 0.85f, SKY_STRENGTH = 0.9f, WASH_ALPHA = 0.26f, VIGNETTE_ALPHA = 0.5f, VIGNETTE_SIZE = 0.28f;

    public final ModeSetting mode = new ModeSetting("mode", "visuals.atmo.mode", List.of(
        new ModeSetting.Option("theme", "visuals.atmo.mode.theme"),
        new ModeSetting.Option("custom", "visuals.atmo.mode.custom")), "theme");
    public final ColorSetting color = new ColorSetting("color", "visuals.atmo.color", 0xFF7EB6);
    public final NumberSetting intensity = new NumberSetting("intensity", "visuals.atmo.intensity", 60, 0, 100, 1);
    public final NumberSetting saturation = new NumberSetting("saturation", "visuals.atmo.saturation", 100, 0, 200, 1);
    public final NumberSetting brightness = new NumberSetting("brightness", "visuals.atmo.brightness", 100, 0, 200, 1);
    public final BooleanSetting smooth = new BooleanSetting("smooth", "visuals.atmo.smooth", true);
    public final BooleanSetting sky = new BooleanSetting("sky", "visuals.atmo.sky", true);
    public final BooleanSetting lighting = new BooleanSetting("lighting", "visuals.atmo.lighting", true);
    public final BooleanSetting horizon = new BooleanSetting("horizon", "visuals.atmo.horizon", true);
    public final BooleanSetting world = new BooleanSetting("world", "visuals.atmo.world", true);

    public final Module module = new Module("atmosphere", "Atmosphere", "visuals.atmo.desc", ModuleCategory.VISUAL,
        List.of(mode, color, intensity, saturation, brightness, smooth, sky, lighting, horizon, world), on -> {});

    // current (smoothed) tones as r, g, b floats: sky, horizon, tone, edge
    private final float[] cur = new float[12];
    private boolean initialized;
    private float fade;
    private long lastNanos;
    private boolean overlayFailed;

    /** True while the module is on or still fading out. Hooks call this first; it is a few field reads. */
    public boolean active() { return module.enabled() || fade > 0.003f; }

    // ---- hooks ----

    /** Fog color (far terrain, horizon). @return true if the color was changed */
    public boolean tintFog(Vector4f fog) {
        if (!active() || !horizon.value()) return false;
        update();
        float k = strength() * FOG_STRENGTH;
        if (k <= 0f) return false;
        int vanilla = AtmosphereColors.pack(fog.x, fog.y, fog.z);
        float day = AtmosphereColors.dayFactor(vanilla);
        float tr = cur[3] * day, tg = cur[4] * day, tb = cur[5] * day;
        fog.x += (tr - fog.x) * k;
        fog.y += (tg - fog.y) * k;
        fog.z += (tb - fog.z) * k;
        return true;
    }

    /** Vanilla sky color (ARGB or RGB int; the high byte is kept). */
    public int skyColor(int vanilla) {
        if (!active() || !sky.value()) return vanilla;
        update();
        return tinted(vanilla, cur[0], cur[1], cur[2], SKY_STRENGTH);
    }

    /** Vanilla cloud color: the sky tone lightened toward white, so clouds stay clouds. */
    public int cloudsColor(int vanilla) {
        if (!active() || !sky.value()) return vanilla;
        update();
        float r = cur[0] + (1f - cur[0]) * 0.4f, g = cur[1] + (1f - cur[1]) * 0.4f, b = cur[2] + (1f - cur[2]) * 0.4f;
        return tinted(vanilla, r, g, b, SKY_STRENGTH);
    }

    /** Draws Lighting (wash) and World (vignette) over the already rendered 3D scene. @return true if something was drawn */
    public boolean drawOverlay(DrawContext draw) {
        if (overlayFailed || !active() || !(lighting.value() || world.value())) return false;
        update();
        float k = strength();
        int w = draw.getScaledWindowWidth(), h = draw.getScaledWindowHeight();
        if (k <= 0.004f || w <= 0 || h <= 0) return false;
        try {
            Render2D r = RenderCore.init().render2d();
            r.begin(draw);
            try {
                if (lighting.value()) {
                    int c = AtmosphereColors.pack(cur[6], cur[7], cur[8]);
                    r.rect(0f, 0f, w, h, withAlpha(c, k * WASH_ALPHA));
                }
                if (world.value()) {
                    int edge = AtmosphereColors.pack(cur[9], cur[10], cur[11]);
                    int solid = withAlpha(edge, k * VIGNETTE_ALPHA), clear = withAlpha(edge, 0f);
                    float s = Math.min(w, h) * VIGNETTE_SIZE;
                    CornerRadii square = CornerRadii.of(0f);
                    r.cornerGradientRect(0f, 0f, w, s, square, solid, solid, clear, clear);            // top
                    r.cornerGradientRect(0f, h - s, w, s, square, clear, clear, solid, solid);        // bottom
                    r.cornerGradientRect(0f, 0f, s, h, square, solid, clear, clear, solid);           // left
                    r.cornerGradientRect(w - s, 0f, s, h, square, clear, solid, solid, clear);        // right
                }
            } finally {
                r.end();
            }
            return true;
        } catch (RuntimeException e) {
            overlayFailed = true;
            GuiLog.warn("Atmosphere overlay failed (logged once, the overlay is off until restart): " + e);
            return false;
        }
    }

    // ---- state ----

    private float strength() { return (float) (intensity.value() / 100.0) * fade; }

    private int tinted(int vanilla, float tr, float tg, float tb, float maxK) {
        float k = strength() * maxK;
        if (k <= 0f) return vanilla;
        int base = vanilla & 0xFFFFFF;
        float day = AtmosphereColors.dayFactor(base);
        int target = AtmosphereColors.pack(tr * day, tg * day, tb * day);
        return (vanilla & 0xFF000000) | AtmosphereColors.blend(base, target, k);
    }

    private static int withAlpha(int rgb, float alpha) {
        return (Math.round(AtmosphereColors.clamp01(alpha) * 255f) << 24) | (rgb & 0xFFFFFF);
    }

    /** Moves the shown colors and the fade toward their targets; frame-rate independent (exponential approach by elapsed time). */
    private void update() {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0f : (float) Math.min(0.25, (now - lastNanos) / 1e9);
        lastNanos = now;

        float want = module.enabled() ? 1f : 0f;
        boolean glide = smooth.value();
        if (!glide) fade = want;
        else {
            fade += (want - fade) * Common.approach(FADE_RATE, dt);
            if (Math.abs(want - fade) < 0.003f) fade = want;
        }

        Tones t = target();
        float[] goal = {
            r(t.sky()), g(t.sky()), b(t.sky()), r(t.horizon()), g(t.horizon()), b(t.horizon()),
            r(t.tone()), g(t.tone()), b(t.tone()), r(t.edge()), g(t.edge()), b(t.edge())};
        if (!initialized || !glide) {
            System.arraycopy(goal, 0, cur, 0, cur.length);
            initialized = module.enabled() || fade > 0f;
        } else {
            float a = Common.approach(COLOR_RATE, dt);
            for (int i = 0; i < cur.length; i++) cur[i] += (goal[i] - cur[i]) * a;
        }
        if (!module.enabled() && fade == 0f) initialized = false;   // the next enable starts from the then-current theme, not from stale colors
    }

    private Tones target() {
        Tones raw = null;
        if ("theme".equals(mode.get()) && BlossomClientGui.initialized()) {
            try {
                AccentPalette p = BlossomClientGui.context().accentThemes().palette();
                raw = AtmosphereColors.fromTheme(p.background() & 0xFFFFFF, p.accent() & 0xFFFFFF, p.lightAccent() & 0xFFFFFF, p.highlight() & 0xFFFFFF);
            } catch (RuntimeException ignored) {
                // the GUI is not ready: use the custom color
            }
        }
        if (raw == null) raw = AtmosphereColors.fromColor(color.rgb());
        return AtmosphereColors.adjust(raw, (float) (saturation.value() / 100.0), (float) (brightness.value() / 100.0));
    }

    private static float r(int rgb) { return ((rgb >> 16) & 0xFF) / 255f; }
    private static float g(int rgb) { return ((rgb >> 8) & 0xFF) / 255f; }
    private static float b(int rgb) { return (rgb & 0xFF) / 255f; }
}
