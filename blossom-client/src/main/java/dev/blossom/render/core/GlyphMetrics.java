package dev.blossom.render.core;

/** Metrics source for text layout. All values are in one consistent unit (physical pixels in practice). */
public interface GlyphMetrics {
    float advance(int codePoint);
    /** Extra advance applied between prev and cp (usually <= 0). */
    float kerning(int prev, int codePoint);
    float ascent();
    float descent();
    float leading();
}
