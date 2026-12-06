package dev.blossom.client.gui.layout;

/** Pure scrolling math. Offsets are positive distances scrolled down from the top. */
public final class ScrollMath {
    private ScrollMath() {}

    public static float maxOffset(float contentH, float viewH) { return Math.max(0f, contentH - viewH); }

    public static float clamp(float offset, float contentH, float viewH) {
        return Math.max(0f, Math.min(offset, maxOffset(contentH, viewH)));
    }

    /** Scrollbar thumb length inside a track of length viewH (never below minThumb, never above the track). */
    public static float thumbLength(float viewH, float contentH, float minThumb) {
        if (contentH <= viewH || contentH <= 0f) return viewH;
        return Math.min(viewH, Math.max(minThumb, viewH * viewH / contentH));
    }

    /** Distance of the thumb's top from the track's top. */
    public static float thumbOffset(float offset, float contentH, float viewH, float thumbLen) {
        float max = maxOffset(contentH, viewH);
        if (max <= 0f) return 0f;
        return (viewH - thumbLen) * Math.max(0f, Math.min(offset, max)) / max;
    }
}
