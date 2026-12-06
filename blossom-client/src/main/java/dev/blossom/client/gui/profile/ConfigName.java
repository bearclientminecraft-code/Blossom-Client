package dev.blossom.client.gui.profile;

import java.util.Locale;
import java.util.Set;

/**
 * Rules for user-typed config names. A name becomes a file name, so it is restricted to letters, digits, space,
 * '-' and '_' (no separators, dots or control characters), at most 24 characters, no Windows device names.
 */
public final class ConfigName {
    public static final int MAX_LENGTH = 24;
    private static final Set<String> RESERVED = Set.of("CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");

    /** @param name trimmed valid name or null; @param errorKey localization key when invalid, else null */
    public record Result(String name, String errorKey) {
        public boolean ok() { return name != null; }
    }

    private ConfigName() {}

    public static boolean allowedChar(int cp) {
        return Character.isLetterOrDigit(cp) || cp == ' ' || cp == '-' || cp == '_';
    }

    public static Result validate(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return new Result(null, "config.err.name_empty");
        if (s.codePointCount(0, s.length()) > MAX_LENGTH) return new Result(null, "config.err.name_long");
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            if (!allowedChar(cp)) return new Result(null, "config.err.name_chars");
            i += Character.charCount(cp);
        }
        if (RESERVED.contains(s.toUpperCase(Locale.ROOT))) return new Result(null, "config.err.name_reserved");
        return new Result(s, null);
    }
}
