package dev.blossom.client.gui.theme;

import java.util.function.LongSupplier;

/**
 * Owns the active Visual Theme and its transition. Knows nothing about accent colors: switching it never touches
 * {@link AccentThemeManager}. Switching mid-transition starts from the currently displayed (interpolated) surface.
 */
public final class VisualThemeManager {
    public static final long TRANSITION_NANOS = 280_000_000L;

    private final LongSupplier clock;
    private final Appearance appearance;
    private final Transition transition = new Transition();
    private VisualTheme target;
    private VisualSurface from;

    public VisualThemeManager(VisualTheme initial, LongSupplier clock) { this(initial, clock, null); }

    /** @param appearance when given, the transition runs at its animation speed */
    public VisualThemeManager(VisualTheme initial, LongSupplier clock, Appearance appearance) {
        this.target = initial;
        this.from = initial.surface();
        this.clock = clock;
        this.appearance = appearance;
    }

    public VisualTheme current() { return target; }

    /** @return true when the theme changed. */
    public boolean set(VisualTheme theme) {
        if (theme == null || theme == target) return false;
        long now = clock.getAsLong();
        this.from = surface(now);
        this.target = theme;
        transition.restart(now, appearance == null ? TRANSITION_NANOS : Appearance.scaleNanos(TRANSITION_NANOS, appearance.animationSpeed()));
        return true;
    }

    public VisualSurface surface() { return surface(clock.getAsLong()); }

    public VisualSurface surface(long nowNanos) {
        float p = transition.progress(nowNanos);
        return p >= 1f ? target.surface() : VisualSurface.lerp(from, target.surface(), p);
    }

    public boolean transitioning() { return transition.running(clock.getAsLong()); }
}
