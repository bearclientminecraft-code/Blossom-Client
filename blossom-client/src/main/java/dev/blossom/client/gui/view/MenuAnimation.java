package dev.blossom.client.gui.view;

import dev.blossom.render.core.Easing;

/**
 * Open/close style of the Blossom menu window. Pure Java (no Minecraft): the Visuals "Animations" module sets it,
 * {@link MenuView} reads it every frame. {@link Style#SMOOTH} at 1.0x is the original look of the menu.
 */
public final class MenuAnimation {
    public enum Style {
        /** Original: fade + short slide up. */
        SMOOTH("smooth", 10f, 220f, 170f, Easing.CUBIC_OUT),
        /** Longer slide with an exponential stop. */
        SLIDE("slide", 34f, 300f, 190f, Easing.EXPO_OUT),
        /** Slide with a soft overshoot. */
        BOUNCE("bounce", 22f, 360f, 180f, Easing.BACK_OUT),
        /** Drops in from above. */
        DROP("drop", -26f, 280f, 180f, Easing.CUBIC_OUT),
        /** Pure fade, no movement. */
        FADE("fade", 0f, 200f, 150f, Easing.QUAD_OUT);

        private final String id;
        private final float slide, openMs, closeMs;
        private final Easing easing;

        Style(String id, float slide, float openMs, float closeMs, Easing easing) {
            this.id = id;
            this.slide = slide;
            this.openMs = openMs;
            this.closeMs = closeMs;
            this.easing = easing;
        }

        public String id() { return id; }
        public float slide() { return slide; }
        public float openMs() { return openMs; }
        public float closeMs() { return closeMs; }
        public Easing easing() { return easing; }

        public static Style byId(String id) {
            for (Style s : values()) if (s.id.equals(id)) return s;
            return SMOOTH;
        }
    }

    private static volatile Style style = Style.SMOOTH;
    private static volatile float speed = 1f;

    private MenuAnimation() {}

    public static Style style() { return style; }

    /** Extra speed multiplier on top of Settings > Appearance > Animation Speed (0.25..100, 100 = practically instant). */
    public static float speed() { return speed; }

    public static void set(Style s, float speedMultiplier) {
        style = s == null ? Style.SMOOTH : s;
        float v = Float.isFinite(speedMultiplier) ? speedMultiplier : 1f;
        speed = Math.max(0.25f, Math.min(100f, v));
    }

    public static void reset() { set(Style.SMOOTH, 1f); }
}
