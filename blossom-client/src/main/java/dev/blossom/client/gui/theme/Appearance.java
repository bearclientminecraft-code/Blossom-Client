package dev.blossom.client.gui.theme;

/**
 * User-adjustable look of the interface that is independent from both Visual and Accent Theme: animation speed,
 * panel opacity and corner roundness. One instance lives in {@code GuiConfig} (persisted) and is read by
 * {@link ThemeEngine} every frame, so a change applies at once to every Visual Theme.
 * Values are clamped and snapped to their step (0.01 everywhere: 1.32x, 67 %, 85 %), NaN/Infinity are rejected.
 * Animation speed 0 means "no animations": every duration becomes 0 (see {@link #scaleMs}). Client thread only.
 */
public final class Appearance {
    public static final float SPEED_MIN = 0.0f, SPEED_MAX = 2.0f, SPEED_STEP = 0.01f, SPEED_DEFAULT = 1.0f;
    public static final float OPACITY_MIN = 0.40f, OPACITY_MAX = 1.0f, OPACITY_STEP = 0.01f, OPACITY_DEFAULT = 1.0f;
    /** 1.0 = the radii of the previous version; the default is a little rounder. */
    public static final float CORNER_MIN = 0.0f, CORNER_MAX = 2.0f, CORNER_STEP = 0.01f, CORNER_DEFAULT = 1.3f;

    private float animationSpeed = SPEED_DEFAULT;
    private float panelOpacity = OPACITY_DEFAULT;
    private float cornerRadius = CORNER_DEFAULT;
    private int revision;

    public float animationSpeed() { return animationSpeed; }
    public float panelOpacity() { return panelOpacity; }
    public float cornerRadius() { return cornerRadius; }
    /** Bumped on every change; lets {@link ThemeEngine} reuse its cached theme while nothing changed. */
    public int revision() { return revision; }

    public boolean setAnimationSpeed(float v) {
        float n = normalize(v, SPEED_MIN, SPEED_MAX, SPEED_STEP, SPEED_DEFAULT);
        if (n == animationSpeed) return false;
        animationSpeed = n;
        revision++;
        return true;
    }

    public boolean setPanelOpacity(float v) {
        float n = normalize(v, OPACITY_MIN, OPACITY_MAX, OPACITY_STEP, OPACITY_DEFAULT);
        if (n == panelOpacity) return false;
        panelOpacity = n;
        revision++;
        return true;
    }

    public boolean setCornerRadius(float v) {
        float n = normalize(v, CORNER_MIN, CORNER_MAX, CORNER_STEP, CORNER_DEFAULT);
        if (n == cornerRadius) return false;
        cornerRadius = n;
        revision++;
        return true;
    }

    /** Clamps to [min, max] and snaps to min + k * step; a non-finite value yields the fallback. */
    static float normalize(float v, float min, float max, float step, float fallback) {
        if (!Float.isFinite(v)) return fallback;
        float c = Math.max(min, Math.min(max, v));
        float snapped = min + Math.round((c - min) / step) * step;
        snapped = Math.round(snapped * 1000f) / 1000f;   // no float noise such as 0.70000005 in the file or the UI
        return Math.max(min, Math.min(max, snapped));
    }

    /** Duration after the animation speed: ms / speed; speed 0 (or a non-finite value) switches the animation off, i.e. 0 ms. */
    public static float scaleMs(float ms, float speed) {
        return speed > 0f && Float.isFinite(speed) ? ms / speed : 0f;
    }

    /** Same as {@link #scaleMs} for nanoseconds (theme transitions). */
    public static long scaleNanos(long nanos, float speed) {
        return speed > 0f && Float.isFinite(speed) ? Math.round(nanos / (double) speed) : 0L;
    }

    /** Parses a stored value; null/garbage gives the fallback. */
    public static float parse(String text, float fallback) {
        if (text == null) return fallback;
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
