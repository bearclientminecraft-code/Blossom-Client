package dev.blossom.render.mc.text;

/** Weight/style selection. Extra weights need extra TTF files; see FontFamily. */
public record FontStyle(boolean bold, boolean italic) {
    public static final FontStyle REGULAR = new FontStyle(false, false);
    public static final FontStyle BOLD = new FontStyle(true, false);
    public static final FontStyle ITALIC = new FontStyle(false, true);
    public static final FontStyle BOLD_ITALIC = new FontStyle(true, true);

    int index() { return (bold ? 1 : 0) | (italic ? 2 : 0); }
}
