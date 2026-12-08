package dev.blossom.client.gui.profile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * A validated-in-shape snapshot of everything a config stores. Null scalar fields mean "not present" (the apply
 * step then leaves the current value alone). {@code ignored} counts entries dropped while decoding.
 * {@code panelOpacity} (0.4..1) and {@code cornerRadius} (0..2) are the Appearance values a config remembers.
 */
public record ProfileData(String visualTheme, String accentTheme, String language, Integer menuKey, String lastTab,
                          Map<String, Boolean> enabled, Map<String, Map<String, String>> settings, int ignored,
                          Float panelOpacity, Float cornerRadius) {
    /** Config without Appearance values (module state files, older callers). */
    public ProfileData(String visualTheme, String accentTheme, String language, Integer menuKey, String lastTab,
                       Map<String, Boolean> enabled, Map<String, Map<String, String>> settings, int ignored) {
        this(visualTheme, accentTheme, language, menuKey, lastTab, enabled, settings, ignored, null, null);
    }

    public ProfileData {
        enabled = Collections.unmodifiableMap(new TreeMap<>(enabled));
        Map<String, Map<String, String>> copy = new TreeMap<>();
        for (Map.Entry<String, Map<String, String>> e : settings.entrySet()) {
            copy.put(e.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(new TreeMap<>(e.getValue()))));
        }
        settings = Collections.unmodifiableMap(copy);
    }
}
