package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;

/** Settings shared by the Visuals modules: theme sync, animation speed 0..2, opacity 0..100 %. */
final class Common {
    private Common() {}

    static BooleanSetting themeSync() { return new BooleanSetting("theme_sync", "visuals.common.theme_sync", false); }

    static NumberSetting speed() { return new NumberSetting("speed", "visuals.common.speed", 1.0, 0.0, 2.0, 0.01); }

    static NumberSetting opacity(double def) { return new NumberSetting("opacity", "visuals.common.opacity", def, 0.0, 100.0, 1.0); }

    /** Frame-rate independent exponential approach: fraction of the remaining distance covered in {@code dt} seconds. */
    static float approach(float rate, float dt) { return 1f - (float) Math.exp(-rate * dt); }

    static float clamp01(float v) { return v < 0f ? 0f : Math.min(v, 1f); }
}
