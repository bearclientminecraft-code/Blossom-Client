package dev.blossom.visuals.hud;

import net.minecraft.client.MinecraftClient;

import java.util.function.BiFunction;

/** Text measuring and the two UI languages. */
public final class HudText {
    /**
     * UNKNOWN: the width method of the project's own TextRenderer (README says it has a text layout, the archive does not
     * include it). When set it must return the width in GUI pixels of {@code text} at font size {@code size}.
     * Fallback: vanilla width scaled to the size, which is only an approximation of the custom font.
     */
    public static BiFunction<String, Float, Float> WIDTH_SOURCE = null;

    private static final int CACHE_MAX = 256;
    private static final java.util.Map<String, Integer> WIDTHS = new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Integer> eldest) { return size() > CACHE_MAX; }
    };

    private HudText() {}

    public static float width(String s, float size) {
        if (s == null || s.isEmpty()) return 0f;
        if (WIDTH_SOURCE != null) return WIDTH_SOURCE.apply(s, size);
        MinecraftClient mc = MinecraftClient.getInstance();
        Integer px = WIDTHS.get(s);
        if (px == null) {
            px = mc.textRenderer.getWidth(s);
            WIDTHS.put(s, px);
        }
        return px * size / 9f;
    }

    public static boolean ru() {
        String l = MinecraftClient.getInstance().options.language;
        return l != null && l.startsWith("ru");
    }

    public static String tr(String ru, String en) { return ru() ? ru : en; }

    public static String clip(String s, float size, float maxW) {
        if (width(s, size) <= maxW) return s;
        String t = s;
        while (t.length() > 1 && width(t + "..", size) > maxW) t = t.substring(0, t.length() - 1);
        return t + "..";
    }
}
