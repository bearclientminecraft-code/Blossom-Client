package dev.blossom.visuals.hud;

import dev.blossom.visuals.hud.core.SpeedMeter;
import dev.blossom.visuals.hud.core.TpsEstimator;

/** Shared live data. Client thread only (the TPS mixin checks the thread before writing). */
public final class HudState {
    public static final TpsEstimator TPS = new TpsEstimator();
    public static final SpeedMeter SPEED = new SpeedMeter();

    private HudState() {}

    public static void resetWorldData() {
        TPS.reset();
        SPEED.reset();
        HudNotifications.clear();
        HudSources.reset();
        HudModuleToggles.reset();
    }
}
