package dev.blossom.client.gui.layout;

/** Axis-aligned rectangle in GUI-scaled pixels. y grows downward. */
public record Rect(float x, float y, float w, float h) {
    public static final Rect EMPTY = new Rect(0f, 0f, 0f, 0f);

    public float right() { return x + w; }
    public float bottom() { return y + h; }
    public float centerX() { return x + w * 0.5f; }
    public float centerY() { return y + h * 0.5f; }

    public boolean contains(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    public Rect inset(float left, float top, float right, float bottom) {
        return new Rect(x + left, y + top, Math.max(0f, w - left - right), Math.max(0f, h - top - bottom));
    }

    public Rect inset(float all) { return inset(all, all, all, all); }

    public Rect translate(float dx, float dy) { return new Rect(x + dx, y + dy, w, h); }
}
