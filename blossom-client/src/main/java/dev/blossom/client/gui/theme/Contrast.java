package dev.blossom.client.gui.theme;

import dev.blossom.render.core.Color;

/** WCAG relative luminance / contrast ratio on opaque RGB, used to keep accent colors readable on any surface. */
public final class Contrast {
    private static final int DARK_TEXT = 0xFF14141A, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

    private Contrast() {}

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    public static double luminance(int c) {
        return 0.2126 * lin(Color.r(c)) + 0.7152 * lin(Color.g(c)) + 0.0722 * lin(Color.b(c));
    }

    /** Contrast ratio 1..21 (alpha ignored). */
    public static double ratio(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Moves fg toward black or white (whichever contrasts more with bg) until the ratio reaches min. Keeps fg's alpha. */
    public static int ensure(int fg, int bg, double min) {
        if (ratio(fg, bg) >= min) return fg;
        int target = ratio(WHITE, bg) >= ratio(BLACK, bg) ? WHITE : BLACK;
        int opaque = Color.withAlpha(fg, 255);
        for (int i = 1; i <= 50; i++) {
            int c = Color.lerp(opaque, target, i / 50f);
            if (ratio(c, bg) >= min) return Color.withAlpha(c, Color.a(fg));
        }
        return Color.withAlpha(target, Color.a(fg));
    }

    /** Text/icon color to put on top of a filled background: white or near-black, whichever reads better. */
    public static int onColor(int bg) {
        return ratio(WHITE, bg) >= ratio(DARK_TEXT, bg) ? WHITE : DARK_TEXT;
    }
}
