package dev.blossom.client.gui.layout;

import java.util.function.ToDoubleFunction;

/** Shortens text with an ellipsis so it fits a width, measuring with any width function (pure, testable). */
public final class TextFit {
    public static final String ELLIPSIS = "\u2026";

    private TextFit() {}

    public static String ellipsize(String text, double maxWidth, ToDoubleFunction<String> measure) {
        if (text.isEmpty() || measure.applyAsDouble(text) <= maxWidth) return text;
        if (measure.applyAsDouble(ELLIPSIS) > maxWidth) return "";
        int lo = 0, hi = text.length();   // largest prefix length (in chars) such that prefix + ellipsis fits
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            int end = mid;
            if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1)) && end < text.length()) end--;
            if (measure.applyAsDouble(text.substring(0, end) + ELLIPSIS) <= maxWidth) lo = mid; else hi = mid - 1;
        }
        int end = lo;
        if (end > 0 && end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return text.substring(0, end).stripTrailing() + ELLIPSIS;
    }
}
