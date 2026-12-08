package dev.blossom.visuals;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.theme.AccentPalette;

import java.util.ArrayList;
import java.util.List;

/**
 * The five Visuals styles shared by Ambience, Block Overlay and Custom Fog. {@link #ordinal()} is the style id the
 * shaders use; the RGB values mirror {@code bfxPalette} in shaders/include/fx.glsl.
 */
public enum VisualStyle {
    ETHEREAL("ethereal", 0x9499BD, 0xDBDEF2, 0xFFFCF7, 0.85f),
    NEBULA("nebula", 0x080314, 0x781FAD, 0x40B3FF, 0.15f),
    ARCTIC("arctic", 0x0D2B52, 0x6BBAF2, 0xE6F7FF, 0.45f),
    OBSIDIAN("obsidian", 0x040406, 0x1A1C24, 0x94A6C2, 0.10f),
    CELESTIAL("celestial", 0x3373D9, 0x8FC9FA, 0xFFD173, 0.35f);

    private final String id;
    private final int deep, main, bright;
    private final float horizonMix;

    VisualStyle(String id, int deep, int main, int bright, float horizonMix) {
        this.id = id;
        this.deep = deep;
        this.main = main;
        this.bright = bright;
        this.horizonMix = horizonMix;
    }

    public String id() { return id; }
    public String labelKey() { return "visuals.style." + id; }

    public static VisualStyle byId(String id) {
        for (VisualStyle s : values()) if (s.id.equals(id)) return s;
        return ETHEREAL;
    }

    public static VisualStyle of(ModeSetting setting) { return byId(setting.get()); }

    public static ModeSetting setting(String id, String nameKey, VisualStyle def) {
        List<ModeSetting.Option> options = new ArrayList<>();
        for (VisualStyle s : values()) options.add(new ModeSetting.Option(s.id, s.labelKey()));
        return new ModeSetting(id, nameKey, options, def.id);
    }

    /**
     * Colors of this style as {deep, main, bright} RGB (no alpha). With {@code themeSync} they come from the GUI
     * accent theme instead (Background mixed toward Accent, Accent, Highlight), so the world follows the menu theme.
     */
    public int[] colors(boolean themeSync) {
        if (themeSync && BlossomClientGui.initialized()) {
            try {
                AccentPalette p = BlossomClientGui.context().accentThemes().palette();
                return new int[] {lerpRgb(p.background(), p.accent(), 0.3f) & 0xFFFFFF, p.accent() & 0xFFFFFF, p.highlight() & 0xFFFFFF};
            } catch (RuntimeException ignored) {
                // fall through to the style palette
            }
        }
        return new int[] {deep, main, bright};
    }

    /** Color where the sky meets the ground: used to tint the vanilla fog so far terrain blends into the custom sky. */
    public int horizon(boolean themeSync) {
        int[] c = colors(themeSync);
        return lerpRgb(c[1], c[2], horizonMix);
    }

    public static int lerpRgb(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
