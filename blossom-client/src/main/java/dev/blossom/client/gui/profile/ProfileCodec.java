package dev.blossom.client.gui.profile;

import dev.blossom.client.gui.module.setting.Setting;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * .properties layout of a config:
 * <pre>
 * format=1
 * visualTheme=dark          accentTheme=blossom     language=ru     menuKey=344     lastTab=combat
 * panelOpacity=0.85         cornerRadius=1.3        (Appearance; optional, older files simply lack them)
 * module.&lt;id&gt;.enabled=true
 * module.&lt;id&gt;.setting.&lt;settingId&gt;=value
 * </pre>
 * Module and setting ids are [A-Za-z0-9_-]+, so the keys split unambiguously on '.'.
 */
public final class ProfileCodec {
    public static final int FORMAT = 1;

    private ProfileCodec() {}

    public static Properties encode(ProfileData d) {
        Properties p = new Properties();
        p.setProperty("format", Integer.toString(FORMAT));
        if (d.visualTheme() != null) p.setProperty("visualTheme", d.visualTheme());
        if (d.accentTheme() != null) p.setProperty("accentTheme", d.accentTheme());
        if (d.language() != null) p.setProperty("language", d.language());
        if (d.menuKey() != null) p.setProperty("menuKey", Integer.toString(d.menuKey()));
        if (d.lastTab() != null) p.setProperty("lastTab", d.lastTab());
        if (d.panelOpacity() != null) p.setProperty("panelOpacity", Float.toString(d.panelOpacity()));
        if (d.cornerRadius() != null) p.setProperty("cornerRadius", Float.toString(d.cornerRadius()));
        for (Map.Entry<String, Boolean> e : d.enabled().entrySet()) p.setProperty("module." + e.getKey() + ".enabled", e.getValue().toString());
        for (Map.Entry<String, Map<String, String>> m : d.settings().entrySet()) {
            for (Map.Entry<String, String> s : m.getValue().entrySet()) {
                p.setProperty("module." + m.getKey() + ".setting." + s.getKey(), s.getValue());
            }
        }
        return p;
    }

    /** @throws ProfileException when the file is not a Blossom config (missing/invalid/newer format). */
    public static ProfileData decode(Properties p) throws ProfileException {
        String fmt = p.getProperty("format");
        if (fmt == null) throw new ProfileException("config.err.format", "");
        int version;
        try {
            version = Integer.parseInt(fmt.trim());
        } catch (NumberFormatException e) {
            throw new ProfileException("config.err.format", fmt);
        }
        if (version < 1 || version > FORMAT) throw new ProfileException("config.err.version", fmt);

        int ignored = 0;
        Integer menuKey = null;
        String mk = p.getProperty("menuKey");
        if (mk != null) {
            try { menuKey = Integer.parseInt(mk.trim()); } catch (NumberFormatException e) { ignored++; }
        }
        Float opacity = finiteFloat(p.getProperty("panelOpacity"));
        Float corner = finiteFloat(p.getProperty("cornerRadius"));
        if (p.getProperty("panelOpacity") != null && opacity == null) ignored++;
        if (p.getProperty("cornerRadius") != null && corner == null) ignored++;
        Map<String, Boolean> enabled = new TreeMap<>();
        Map<String, Map<String, String>> settings = new HashMap<>();
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("module.")) continue;
            String rest = key.substring("module.".length());
            int dot = rest.indexOf('.');
            if (dot <= 0) { ignored++; continue; }
            String id = rest.substring(0, dot), tail = rest.substring(dot + 1);
            if (!id.matches(Setting.ID_PATTERN)) { ignored++; continue; }
            String value = p.getProperty(key);
            if (tail.equals("enabled")) {
                if ("true".equals(value)) enabled.put(id, true);
                else if ("false".equals(value)) enabled.put(id, false);
                else ignored++;
            } else if (tail.startsWith("setting.") && tail.substring(8).matches(Setting.ID_PATTERN)) {
                settings.computeIfAbsent(id, k -> new TreeMap<>()).put(tail.substring(8), value);
            } else {
                ignored++;
            }
        }
        return new ProfileData(blankToNull(p.getProperty("visualTheme")), blankToNull(p.getProperty("accentTheme")),
            blankToNull(p.getProperty("language")), menuKey, blankToNull(p.getProperty("lastTab")), enabled, settings, ignored, opacity, corner);
    }

    /** A stored float, or null when absent, unparsable or not finite. */
    private static Float finiteFloat(String text) {
        if (text == null) return null;
        try {
            float v = Float.parseFloat(text.trim());
            return Float.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
