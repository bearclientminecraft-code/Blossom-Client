package dev.blossom.client.gui.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Registry and selector of accent themes. New themes are added with {@link #register}; the Themes tab iterates
 * {@link #all()}, so they appear in the grid without further code. Independent from {@link VisualThemeManager}.
 */
public final class AccentThemeManager {
    public static final long TRANSITION_NANOS = 280_000_000L;

    private final LongSupplier clock;
    private final Map<String, AccentTheme> themes = new LinkedHashMap<>();
    private final Appearance appearance;
    private final Transition transition = new Transition();
    private AccentTheme target;
    private AccentPalette from;

    /** @param defaultTheme registered first and selected initially */
    public AccentThemeManager(AccentTheme defaultTheme, LongSupplier clock) { this(defaultTheme, clock, null); }

    /** @param appearance when given, the transition runs at its animation speed */
    public AccentThemeManager(AccentTheme defaultTheme, LongSupplier clock, Appearance appearance) {
        this.clock = clock;
        this.appearance = appearance;
        register(defaultTheme);
        this.target = defaultTheme;
        this.from = defaultTheme.palette();
    }

    public void register(AccentTheme theme) {
        if (themes.putIfAbsent(theme.id(), theme) != null) throw new IllegalArgumentException("duplicate accent theme id: " + theme.id());
    }

    public List<AccentTheme> all() { return Collections.unmodifiableList(new ArrayList<>(themes.values())); }

    /** @return the theme or null when the id is unknown. */
    public AccentTheme find(String id) { return id == null ? null : themes.get(id.trim()); }

    public AccentTheme current() { return target; }

    /** @return true when the selection changed; unknown ids are ignored. */
    public boolean set(String id) {
        AccentTheme t = find(id);
        if (t == null || t == target) return false;
        long now = clock.getAsLong();
        this.from = palette(now);
        this.target = t;
        transition.restart(now, appearance == null ? TRANSITION_NANOS : Appearance.scaleNanos(TRANSITION_NANOS, appearance.animationSpeed()));
        return true;
    }

    /**
     * Selects a theme without a transition (restoring the saved choice at startup, so the menu does not fade from the
     * default palette on the first open). @return true when the selection changed; unknown ids are ignored.
     */
    public boolean setInstant(String id) {
        AccentTheme t = find(id);
        if (t == null || t == target) return false;
        this.target = t;
        this.from = t.palette();
        transition.restart(clock.getAsLong(), 0L);
        return true;
    }

    public AccentPalette palette() { return palette(clock.getAsLong()); }

    public AccentPalette palette(long nowNanos) {
        float p = transition.progress(nowNanos);
        return p >= 1f ? target.palette() : AccentPalette.lerp(from, target.palette(), p);
    }
}
