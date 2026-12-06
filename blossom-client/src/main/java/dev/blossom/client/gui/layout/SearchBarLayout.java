package dev.blossom.client.gui.layout;

/**
 * Pure geometry of the expandable search bar. The bar is anchored at the LEFT edge of its slot (the search
 * rectangle of the header) and grows to the right: at {@code k = 0} it is a circle of diameter = slot height,
 * at {@code k = 1} it fills the whole slot. The magnifier stays in the left square, the clear and collapse
 * buttons sit at the right end, the text field takes what is left between them.
 */
public final class SearchBarLayout {
    private SearchBarLayout() {}

    /** Magnifier size in design units (at u = 1). */
    public static final float ICON_SIZE = 6.2f;
    /** Closed circle shrinks by this share while pressed. */
    public static final float PRESS_SHRINK = 0.08f;

    public record Geometry(Rect bar, Rect icon, Rect clear, Rect collapse, Rect text) {}

    private static float clamp01(float v) { return v < 0f ? 0f : Math.min(v, 1f); }

    /** The bar rectangle for expansion progress k (clamped to 0..1). */
    public static Rect bar(Rect slot, float k) {
        float h = slot.h(), kk = clamp01(k);
        float w = kk >= 1f ? Math.max(slot.w(), h) : h + Math.max(0f, slot.w() - h) * kk;   // exactly the slot at k = 1
        return new Rect(slot.x(), slot.y(), w, h);
    }

    /**
     * @param showClear true while the query is not empty (the clear button exists only then)
     */
    public static Geometry compute(Rect slot, float k, boolean showClear) {
        Rect bar = bar(slot, k);
        float h = bar.h();
        Rect icon = new Rect(bar.x(), bar.y(), h, h);
        Rect collapse = new Rect(bar.right() - h, bar.y(), h, h);
        Rect clear = showClear ? new Rect(collapse.x() - h, bar.y(), h, h) : new Rect(collapse.x(), bar.y(), 0f, h);
        float left = icon.right();
        float right = showClear ? clear.x() : collapse.x();
        Rect text = new Rect(left, bar.y(), Math.max(0f, right - left), h);
        return new Geometry(bar, icon, clear, collapse, text);
    }

    /** True when (x, y) is inside the bar; a closed bar is a circle, so the square's corners do not count. */
    public static boolean hit(Rect bar, double x, double y) {
        if (!bar.contains(x, y)) return false;
        if (bar.w() > bar.h() * 1.02f) return true;
        double r = bar.h() / 2.0, dx = x - bar.centerX(), dy = y - bar.centerY();
        return dx * dx + dy * dy <= r * r;
    }

    /** The rectangle scaled about its center. */
    public static Rect scaled(Rect r, float s) {
        float w = r.w() * s, h = r.h() * s;
        return new Rect(r.centerX() - w / 2f, r.centerY() - h / 2f, w, h);
    }
}
