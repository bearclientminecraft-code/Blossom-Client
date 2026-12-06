package dev.blossom.client.gui.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Key/value localization from UTF-8 .properties files (assets/blossom_render/lang/NAME.properties).
 * Lookup order: selected language, English, then the key itself (so a missing key is visible, not blank).
 */
public final class Localization {
    public static final List<String> SUPPORTED = List.of("en", "ru", "de");
    public static final String FALLBACK = "en";
    public static final String AUTO = "auto";

    @FunctionalInterface
    public interface ResourceOpener {
        /** @return the stream, or null when the resource does not exist */
        InputStream open(String path) throws IOException;
    }

    private final String language;
    private final Map<String, String> primary;
    private final Map<String, String> fallback;

    private Localization(String language, Map<String, String> primary, Map<String, String> fallback) {
        this.language = language;
        this.primary = primary;
        this.fallback = fallback;
    }

    /** Maps the configured value ("auto" or a supported code) and the system locale to a supported language. */
    public static String resolve(String configured, Locale system) {
        String c = configured == null ? AUTO : configured.trim().toLowerCase(Locale.ROOT);
        if (SUPPORTED.contains(c)) return c;
        String sys = system == null ? FALLBACK : system.getLanguage().toLowerCase(Locale.ROOT);
        return SUPPORTED.contains(sys) ? sys : FALLBACK;
    }

    public static Localization load(String language, ResourceOpener opener) {
        Map<String, String> fb = read(FALLBACK, opener);
        Map<String, String> primary = language.equals(FALLBACK) ? fb : read(language, opener);
        return new Localization(language, primary, fb);
    }

    public String language() { return language; }

    public String tr(String key) {
        String v = primary.get(key);
        if (v == null) v = fallback.get(key);
        return v != null ? v : key;
    }

    /** Translation with {0}, {1}... replaced by the arguments. */
    public String format(String key, Object... args) {
        String s = tr(key);
        for (int i = 0; i < args.length; i++) s = s.replace("{" + i + "}", String.valueOf(args[i]));
        return s;
    }

    /** Translates when {@code keyOrText} is a known key, otherwise returns it unchanged (module names, plain labels). */
    public String trOr(String keyOrText) { return has(keyOrText) ? tr(keyOrText) : keyOrText; }

    public boolean has(String key) { return primary.containsKey(key) || fallback.containsKey(key); }

    private static Map<String, String> read(String lang, ResourceOpener opener) {
        Map<String, String> out = new HashMap<>();
        String path = "/assets/blossom_render/lang/" + lang + ".properties";
        try (InputStream in = opener.open(path)) {
            if (in == null) return out;
            Properties p = new Properties();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String k : p.stringPropertyNames()) out.put(k, p.getProperty(k));
        } catch (IOException | IllegalArgumentException e) {
            // A broken file degrades to "key shown instead of text"; the caller can detect it via has().
        }
        return out;
    }
}
