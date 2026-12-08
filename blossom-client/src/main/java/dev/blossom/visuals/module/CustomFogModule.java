package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.visuals.VisualStyle;
import dev.blossom.visuals.render.FxClock;
import org.joml.Vector4f;

import java.util.List;

/**
 * Custom Fog: distance fog colored in one of the five Visuals styles (or the GUI theme), with a slow color drift,
 * adjustable start and distance, and an option to clear the thick fog of water, lava and powder snow.
 *
 * Vanilla (1.21.6+) writes six fog distances: environmental start/end (liquids, blindness, weather) and render
 * distance start/end. Render-distance start is about 90 % of its end in vanilla, which is used to derive the end
 * from the start without depending on the order in which the values are modified.
 */
public final class CustomFogModule {
    private static final float NO_FOG = 1.0e6f;

    public final ModeSetting style = VisualStyle.setting("style", "visuals.fog.style", VisualStyle.ARCTIC);
    public final BooleanSetting themeSync = Common.themeSync();
    public final NumberSetting tint = new NumberSetting("tint", "visuals.fog.tint", 70, 0, 100, 1);
    public final NumberSetting start = new NumberSetting("start", "visuals.fog.start", 40, 0, 95, 1);
    public final NumberSetting distance = new NumberSetting("distance", "visuals.fog.distance", 100, 10, 100, 1);
    public final BooleanSetting clearLiquids = new BooleanSetting("clear_liquids", "visuals.fog.clear_liquids", false);
    public final NumberSetting speed = Common.speed();

    public final Module module = new Module("custom_fog", "Custom Fog", "visuals.fog.desc", ModuleCategory.VISUAL,
        List.of(style, themeSync, tint, start, distance, clearLiquids, speed), on -> {});

    private final FxClock clock = new FxClock();

    public boolean active() { return module.enabled(); }

    /** Mixes the fog color toward the (slowly drifting) style color by Tint. */
    public void tintColor(Vector4f color) {
        float k = (float) (tint.value() / 100.0);
        if (k <= 0f) return;
        int[] c = VisualStyle.of(style).colors(themeSync.value());
        float t = clock.advance(speed.value());
        float w = 0.5f + 0.5f * (float) Math.sin(t * 0.6);
        int a = VisualStyle.lerpRgb(c[0], c[1], 0.65f + 0.35f * w);
        int rgb = VisualStyle.lerpRgb(a, c[2], 0.25f * (1f - w));
        color.x += (((rgb >> 16) & 0xFF) / 255f - color.x) * k;
        color.y += (((rgb >> 8) & 0xFF) / 255f - color.y) * k;
        color.z += ((rgb & 0xFF) / 255f - color.z) * k;
    }

    public float environmentalStart(float v) { return clears(v) ? NO_FOG : v; }

    public float environmentalEnd(float v) { return clears(v) ? NO_FOG + 1f : v; }

    public float renderDistanceStart(float v) {
        if (!active() || !(v < 1e30f)) return v;
        float end = v / 0.9f * (float) (distance.value() / 100.0);
        return end * (float) (start.value() / 100.0);
    }

    public float renderDistanceEnd(float v) {
        if (!active() || !(v < 1e30f)) return v;
        return Math.max(1f, v * (float) (distance.value() / 100.0));
    }

    private boolean clears(float v) { return active() && clearLiquids.value() && v < 1e30f; }
}
