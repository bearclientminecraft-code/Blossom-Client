package dev.blossom.render.core;

import java.util.ArrayList;
import java.util.List;

/** Line measurement and wrapping on top of GlyphMetrics. */
public final class TextLayout {
    private TextLayout() {}

    public static float lineHeight(GlyphMetrics m) { return m.ascent() + m.descent() + m.leading(); }

    /** Width of the widest line of s (lines split on '\n'). */
    public static float width(CharSequence s, GlyphMetrics m) {
        float best = 0f, cur = 0f;
        int prev = -1;
        for (int i = 0; i < s.length(); ) {
            int cp = Character.codePointAt(s, i);
            i += Character.charCount(cp);
            if (cp == '\n') { best = Math.max(best, cur); cur = 0f; prev = -1; continue; }
            if (prev >= 0) cur += m.kerning(prev, cp);
            cur += m.advance(cp);
            prev = cp;
        }
        return Math.max(best, cur);
    }

    /** Greedy word wrap. Words longer than maxWidth are broken at code point boundaries. */
    public static List<String> wrap(String text, float maxWidth, GlyphMetrics m) {
        List<String> lines = new ArrayList<>();
        for (String para : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (width(candidate, m) <= maxWidth) {
                    line.setLength(0);
                    line.append(candidate);
                    continue;
                }
                if (line.length() > 0) { lines.add(line.toString()); line.setLength(0); }
                if (width(word, m) <= maxWidth) { line.append(word); continue; }
                StringBuilder chunk = new StringBuilder();
                for (int i = 0; i < word.length(); ) {
                    int cp = word.codePointAt(i);
                    i += Character.charCount(cp);
                    String next = chunk + new String(Character.toChars(cp));
                    if (chunk.length() > 0 && width(next, m) > maxWidth) {
                        lines.add(chunk.toString());
                        chunk.setLength(0);
                    }
                    chunk.appendCodePoint(cp);
                }
                line.append(chunk);
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
