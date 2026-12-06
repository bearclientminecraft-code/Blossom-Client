package dev.blossom.render.core;

/** Corner radii in GUI pixels. Order: top-left, top-right, bottom-right, bottom-left (y grows downward). */
public record CornerRadii(float tl, float tr, float br, float bl) {
    public static final CornerRadii ZERO = new CornerRadii(0, 0, 0, 0);

    public static CornerRadii of(float r) { return new CornerRadii(r, r, r, r); }
    public static CornerRadii top(float r) { return new CornerRadii(r, r, 0, 0); }
    public static CornerRadii bottom(float r) { return new CornerRadii(0, 0, r, r); }
    public static CornerRadii left(float r) { return new CornerRadii(r, 0, 0, r); }
    public static CornerRadii right(float r) { return new CornerRadii(0, r, r, 0); }

    public float max() { return Math.max(Math.max(tl, tr), Math.max(br, bl)); }
}
