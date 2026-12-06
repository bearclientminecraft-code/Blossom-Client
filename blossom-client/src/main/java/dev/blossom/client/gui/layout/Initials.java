package dev.blossom.client.gui.layout;

import java.util.Locale;

/** Avatar initials: the first letter or digit of the name, upper-cased; "?" when there is none. */
public final class Initials {
    private Initials() {}

    public static String of(String name) {
        if (name == null) return "?";
        for (int i = 0; i < name.length(); ) {
            int cp = name.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return new String(Character.toChars(cp)).toUpperCase(Locale.ROOT);
            i += Character.charCount(cp);
        }
        return "?";
    }
}
