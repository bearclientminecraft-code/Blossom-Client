package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.render.mc.WorldLayers;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.VisualStyle;
import dev.blossom.visuals.render.FxClock;
import dev.blossom.visuals.render.FxGeometry;
import dev.blossom.visuals.render.FxVertex;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector4f;

import java.util.List;

/**
 * Ambience: fixed time of day (Time Set) and a shader sky in one of the five Visuals styles (Custom Sky).
 * Time changes glide to the new value along the shorter way round the clock; the day count (moon phase) is kept.
 * The sky is drawn at the far plane after the world, so it only replaces the vanilla sky, never terrain; distant
 * terrain fog is tinted toward the style's horizon color so it blends into the new sky.
 */
public final class AmbienceModule {
    public static final long DAY = 24000L;

    public final BooleanSetting timeSet = new BooleanSetting("time_set", "visuals.ambience.time_set", false);
    public final NumberSetting time = new NumberSetting("time", "visuals.ambience.time", 6000, 0, DAY, 1);
    public final BooleanSetting customSky = new BooleanSetting("custom_sky", "visuals.ambience.custom_sky", true);
    public final ModeSetting skyStyle = VisualStyle.setting("sky_style", "visuals.ambience.sky_style", VisualStyle.NEBULA);
    public final BooleanSetting themeSync = Common.themeSync();
    public final NumberSetting speed = Common.speed();
    public final NumberSetting opacity = Common.opacity(100);

    public final Module module = new Module("ambience", "Ambience", "visuals.ambience.desc", ModuleCategory.VISUAL,
        List.of(timeSet, time, customSky, skyStyle, themeSync, speed, opacity), on -> {});

    private final FxClock clock = new FxClock();
    private double shownTime = -1;
    private long lastTimeNanos;

    // ---- Time Set ----

    /** @param vanilla the real time of day of the client world; @return the time to report instead */
    public long timeOfDay(long vanilla) {
        if (!module.enabled() || !timeSet.value()) {
            shownTime = -1;
            return vanilla;
        }
        double target = time.value() % DAY;
        long now = System.nanoTime();
        if (shownTime < 0) {
            shownTime = target;
        } else {
            float dt = (float) Math.min(0.25, (now - lastTimeNanos) / 1e9);
            double diff = ((target - shownTime) % DAY + DAY + DAY / 2.0) % DAY - DAY / 2.0;   // shorter way, -12000..12000
            if (Math.abs(diff) < 0.5) shownTime = target;
            else shownTime = ((shownTime + diff * Common.approach(5f, dt)) % DAY + DAY) % DAY;
        }
        lastTimeNanos = now;
        long day = Math.floorDiv(vanilla, DAY);
        return day * DAY + Math.round(shownTime) % DAY;
    }

    // ---- Custom Sky ----

    public boolean skyActive() { return module.enabled() && customSky.value() && opacity.value() > 0.0; }

    public void renderSky(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        if (!skyActive() || MinecraftClient.getInstance().world == null) return;
        HookStatus.hit("sky");
        float t = clock.advance(speed.value());
        VisualStyle style = VisualStyle.of(skyStyle);
        boolean sync = themeSync.value();
        int[] c = style.colors(sync);
        FxVertex.Params p = new FxVertex.Params(c[1], (float) (opacity.value() / 100.0), t, 1f, c[0], c[2],
            sync ? FxVertex.FLAG_THEME_SYNC : 0, style.ordinal());
        FxGeometry.skyCube(consumers.getBuffer(WorldLayers.SKY), matrices.peek().getPositionMatrix(), 64f, p);
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(WorldLayers.SKY);
    }

    /** Tints the fog color toward the sky's horizon so far terrain fades into the custom sky. */
    public boolean tintFog(Vector4f color) {
        if (!skyActive()) return false;
        int rgb = VisualStyle.of(skyStyle).horizon(themeSync.value());
        float k = (float) (opacity.value() / 100.0) * 0.85f;
        color.x += (((rgb >> 16) & 0xFF) / 255f - color.x) * k;
        color.y += (((rgb >> 8) & 0xFF) / 255f - color.y) * k;
        color.z += ((rgb & 0xFF) / 255f - color.z) * k;
        return true;
    }
}
