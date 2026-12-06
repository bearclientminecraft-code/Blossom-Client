package dev.blossom.render.mc;
import dev.blossom.render.mc.text.FontStyle;
public final class TextRenderer {
    public static final String DEFAULT_FAMILY = "default"; public static int texts; public static final java.util.List<String> drawn = new java.util.ArrayList<>();
    public float draw(Render2D r, String fam, String t, float x, float y, float s, int c, FontStyle st, boolean sh) { if (!Float.isFinite(x) || !Float.isFinite(y)) throw new IllegalStateException("bad text pos " + t); texts++; drawn.add(t); return width(fam, t, s, st); }
    public float width(String fam, String t, float s, FontStyle st) { return t.length() * s * 0.55f; }
    public float ascent(String fam, float s, FontStyle st) { return s * 0.97f; }
    public float lineHeight(String fam, float s, FontStyle st) { return s * 1.2f; }
}
