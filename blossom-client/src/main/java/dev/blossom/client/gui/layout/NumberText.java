package dev.blossom.client.gui.layout;

import java.util.OptionalDouble;
import java.util.regex.Pattern;

/**
 * Parsing of a number the user typed into a slider value ("1.32", "1,32", "67%", "1.5x"). Pure, no Minecraft types.
 * Both '.' and ',' are accepted as the decimal separator; one trailing '%' or 'x' is ignored; anything else
 * (empty text, two separators, letters, NaN/Infinity, exponents) is rejected.
 */
public final class NumberText {
    private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+(?:[.,]\\d*)?|[.,]\\d+)");

    private NumberText() {}

    public static OptionalDouble parse(String text) {
        if (text == null) return OptionalDouble.empty();
        String s = text.strip();
        if (!s.isEmpty()) {
            char last = s.charAt(s.length() - 1);
            if (last == '%' || last == 'x' || last == 'X') s = s.substring(0, s.length() - 1).strip();
        }
        if (!NUMBER.matcher(s).matches()) return OptionalDouble.empty();
        try {
            double v = Double.parseDouble(s.replace(',', '.'));
            return Double.isFinite(v) ? OptionalDouble.of(v) : OptionalDouble.empty();
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
    }

    /** Characters the value field accepts (typing and paste). */
    public static boolean allowedChar(int cp) {
        return (cp >= '0' && cp <= '9') || cp == '.' || cp == ',' || cp == '-' || cp == '+' || cp == '%' || cp == 'x' || cp == 'X';
    }
}
