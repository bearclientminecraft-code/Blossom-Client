package dev.blossom.client.gui.layout;

import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ColorSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;

import java.util.List;

/** Heights (design units) of module cards and their expanded settings panel. */
public final class SettingsMetrics {
    public static final float HEADER_H = 20f, CARD_GAP = 4f;
    public static final float PANEL_PAD = 3f, ROW_GAP = 1.5f, PANEL_INSET = 4f;
    public static final float BOOL_H = 12f, MODE_H = 12f, KEY_H = 12f, COLOR_H = 12f, NUMBER_H = 19f;

    private SettingsMetrics() {}

    public static float rowHeight(Setting<?> s) {
        return switch (s) {
            case BooleanSetting b -> BOOL_H;
            case NumberSetting n -> NUMBER_H;
            case ModeSetting m -> MODE_H;
            case KeySetting k -> KEY_H;
            case ColorSetting c -> COLOR_H;
        };
    }

    /** Height of the panel for these settings; 0 when there are none (no panel, no expand control). */
    public static float panelHeight(List<Setting<?>> settings) {
        if (settings.isEmpty()) return 0f;
        float h = PANEL_PAD * 2f;
        for (int i = 0; i < settings.size(); i++) h += rowHeight(settings.get(i)) + (i > 0 ? ROW_GAP : 0f);
        return h;
    }

    /** Full card height for an expansion fraction k (0 collapsed .. 1 expanded). */
    public static float cardHeight(List<Setting<?>> settings, float k) {
        float panel = panelHeight(settings);
        return HEADER_H + (panel > 0f ? PANEL_INSET + panel : 0f) * Math.max(0f, Math.min(1f, k));
    }
}
