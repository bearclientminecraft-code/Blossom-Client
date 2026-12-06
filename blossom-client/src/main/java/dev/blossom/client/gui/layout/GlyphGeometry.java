package dev.blossom.client.gui.layout;

/**
 * Glyph geometry used to optically center text, expressed in em (1.0 = font size).
 *
 * Provenance (measured here with fontTools on the supplied/bundled files, not in game):
 *  - Blacksword.otf, unitsPerEm 1000: ink of 'B' spans x -3.3..1278.2 and y -220..820 (units); hhea ascent 1082.
 *  - Inter, unitsPerEm 2048: OS/2 sCapHeight 1490, hhea ascent 1984 (same in Regular and SemiBold).
 * The renderer places the baseline at (line top + ascent), so a vertical center is
 * top = centerY + centerAboveBaselineEm * size - ascent.
 */
public final class GlyphGeometry {
    private GlyphGeometry() {}

    /** Blacksword 'B': ink left edge relative to the pen origin. */
    public static final float BLACKSWORD_B_INK_LEFT_EM = -0.0033f;
    /** Blacksword 'B': ink right edge relative to the pen origin (wider than the 1.223 em advance). */
    public static final float BLACKSWORD_B_INK_RIGHT_EM = 1.2782f;
    /** Blacksword 'B': vertical center of the ink above the baseline. */
    public static final float BLACKSWORD_B_INK_CENTER_EM = 0.300f;

    /**
     * Sum of the horizontal advances of "Blossom Client" in default-Bold.otf (unitsPerEm 2048, hmtx, no kerning): 7.2061 em.
     * Measured with fontTools on the bundled file; used only by the pure layout checks, the logo itself measures the real text.
     */
    public static final float BRAND_BOLD_ADVANCE_EM = 7.2061f;

    /** Inter: vertical center of a capital letter above the baseline (capHeight / 2). */
    public static final float INTER_CAP_CENTER_EM = 1490f / 2048f / 2f;
}
