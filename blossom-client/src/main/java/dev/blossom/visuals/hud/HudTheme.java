package dev.blossom.visuals.hud;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.visuals.hud.core.HudColors;

import java.util.function.Supplier;

/** Resolves HUD colors from the client theme (accent) and the Visual style (Dark / Light / Liquid Glass). */
public final class HudTheme {
    public enum Style { DARK, LIGHT, GLASS }

    public record Colors(Style style, int accent, int panel, int text, int sub, int track, int gold) {
        public boolean glass() { return style == Style.GLASS; }
    }

    /**
     * UNKNOWN: how the existing GUI exposes the selected Visual style (settings.visual: Dark / Light / Liquid Glass).
     * The archive has no Theme class. Replace this supplier with the real accessor and return null for "unknown".
     * Until then the module setting "Style" decides (default Sync -> this supplier -> Dark when it returns null).
     */
    public static Supplier<Style> VISUAL_STYLE_SOURCE = () -> null;

    private static final int FALLBACK_ACCENT = 0xFFF2A0C0;
    public static final int GOLD = 0xFFFFC53D;

    private HudTheme() {}

    public static Colors resolve(String styleSetting) {
        Style st = switch (styleSetting == null ? "" : styleSetting) {
            case "dark" -> Style.DARK;
            case "light" -> Style.LIGHT;
            case "glass" -> Style.GLASS;
            default -> {
                Style s = VISUAL_STYLE_SOURCE.get();
                yield s == null ? Style.DARK : s;
            }
        };
        int accent = accent();
        return switch (st) {
            case DARK -> new Colors(st, accent, HudColors.withAlpha(HudColors.mix(0xFF0F111A, accent, 0.08f), 0xC8),
                0xFFF2F4FA, 0xFF9AA0B4, 0x33FFFFFF, GOLD);
            case LIGHT -> new Colors(st, accent, HudColors.withAlpha(HudColors.mix(0xFFF5F6FA, accent, 0.10f), 0xE0),
                0xFF1B1D29, 0xFF626880, 0x26000000, 0xFFE0A400);
            case GLASS -> new Colors(st, accent, HudColors.withAlpha(HudColors.mix(0xFFFFFFFF, accent, 0.20f), 0x34),
                0xFFFFFFFF, 0xFFD6DAE8, 0x33FFFFFF, GOLD);
        };
    }

    private static int accent() {
        try {
            return BlossomClientGui.context().accentThemes().current().palette().accent();
        } catch (RuntimeException e) {
            return FALLBACK_ACCENT; // GUI not ready yet
        }
    }
}
