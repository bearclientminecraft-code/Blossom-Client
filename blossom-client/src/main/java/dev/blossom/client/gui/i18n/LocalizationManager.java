package dev.blossom.client.gui.i18n;

import java.util.List;
import java.util.Locale;

/** Central, switchable localization. Components read {@link #current()} each frame, so a change applies at once. */
public final class LocalizationManager {
    /** Native names are intentionally not translated: a language is always recognizable in its own name. */
    public record Language(String code, String nativeName) {}

    public static final List<Language> LANGUAGES = List.of(
        new Language("ru", "\u0420\u0443\u0441\u0441\u043a\u0438\u0439"),
        new Language("en", "English"),
        new Language("de", "Deutsch"));

    private final Localization.ResourceOpener opener;
    private Localization current;

    public LocalizationManager(Localization.ResourceOpener opener, String configured, Locale system) {
        this.opener = opener;
        this.current = Localization.load(Localization.resolve(configured, system), opener);
    }

    public Localization current() { return current; }

    public String code() { return current.language(); }

    /** @return true when the language changed; unsupported codes are ignored. */
    public boolean set(String code) {
        if (code == null || !Localization.SUPPORTED.contains(code) || code.equals(current.language())) return false;
        current = Localization.load(code, opener);
        return true;
    }
}
