package dev.blossom.client.gui.layout;

/**
 * Pure sizing of the brand mark "[B] Blossom Client" so it always fits the rectangle it is given.
 * Metrics are design units at u = 1. The decorative B and the product name are scaled together by one factor
 * (never separately), so the proportions of the logo are kept when it has to shrink.
 */
public final class LogoLayout {
    private LogoLayout() {}

    public static final float B_SIZE = 7.5f, TITLE_SIZE = 6.6f, GAP = 3.2f;

    /** Result of {@link #fit}: the uniform factor and the resulting total ink width (both in pixels / factor). */
    public record Fit(float scale, float totalWidth) {}

    /**
     * @param availW   width of the logo rectangle in pixels
     * @param bInkW    ink width of the B at its unscaled size, pixels
     * @param gap      gap between B and text at its unscaled size, pixels
     * @param textW    width of the product name at its unscaled size, pixels
     * @return scale 1 when everything fits, otherwise the factor that makes the total exactly fill {@code availW}
     */
    public static Fit fit(float availW, float bInkW, float gap, float textW) {
        float total = bInkW + gap + textW;
        if (!(total > 0f) || !(availW > 0f)) return new Fit(1f, Math.max(total, 0f));
        float scale = total <= availW ? 1f : availW / total;
        return new Fit(scale, total * scale);
    }
}
