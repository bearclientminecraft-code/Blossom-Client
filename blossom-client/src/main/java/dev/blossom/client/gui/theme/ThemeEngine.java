package dev.blossom.client.gui.theme;

import java.util.EnumMap;
import java.util.function.LongSupplier;

/**
 * Composes the two independent managers and the user's {@link Appearance} into the per-frame {@link Theme}.
 * The resolved theme is cached while the surface, the palette and the appearance are unchanged (every frame at
 * rest), so the menu allocates nothing per frame outside theme transitions.
 */
public final class ThemeEngine {
    private final VisualThemeManager visual;
    private final AccentThemeManager accent;
    private final Appearance appearance;

    private VisualSurface cachedSurface;
    private AccentPalette cachedPalette;
    private int cachedRevision = -1;
    private Theme cached;

    /** Fixed gray palette behind {@link #neutral()}: it never changes with the selected accent theme. */
    private static final AccentPalette NEUTRAL_PALETTE = new AccentPalette(0xFF1C1C20, 0xFF383840, 0xFFA8A8B2, 0xFF8C8C98, 0xFFC8C8D0);
    private VisualSurface neutralSurface;
    private int neutralRevision = -1;
    private Theme neutralTheme;

    private final EnumMap<VisualTheme, VisualSurface> previews = new EnumMap<>(VisualTheme.class);
    private AccentPalette previewPalette;

    public ThemeEngine(VisualThemeManager visual, AccentThemeManager accent) { this(visual, accent, new Appearance()); }

    public ThemeEngine(VisualThemeManager visual, AccentThemeManager accent, Appearance appearance) {
        this.visual = visual;
        this.accent = accent;
        this.appearance = appearance;
    }

    public static ThemeEngine create(VisualTheme initialVisual, String initialAccentId, LongSupplier clock) {
        return create(initialVisual, initialAccentId, clock, new Appearance());
    }

    public static ThemeEngine create(VisualTheme initialVisual, String initialAccentId, LongSupplier clock, Appearance appearance) {
        AccentThemeManager a = new AccentThemeManager(BlossomTheme.THEME, clock, appearance);
        for (AccentTheme t : PremiumThemes.ALL) a.register(t);   // Blossom stays first and is the default
        a.setInstant(initialAccentId);   // the saved choice, without a fade from Blossom; an unknown id keeps the default
        VisualThemeManager v = new VisualThemeManager(initialVisual == null ? VisualTheme.DARK : initialVisual, clock, appearance);
        return new ThemeEngine(v, a, appearance);
    }

    public VisualThemeManager visual() { return visual; }
    public AccentThemeManager accent() { return accent; }
    public Appearance appearance() { return appearance; }

    /** Snapshot for one frame. */
    public Theme resolve() {
        VisualSurface s = visual.surface();
        AccentPalette p = accent.palette();
        int rev = appearance.revision();
        if (cached != null && s == cachedSurface && p == cachedPalette && rev == cachedRevision) return cached;
        cachedSurface = s;
        cachedPalette = p;
        cachedRevision = rev;
        cached = new ResolvedTheme(SurfaceTint.apply(s, p), p, appearance.panelOpacity(), appearance.cornerRadius(), appearance.animationSpeed());
        return cached;
    }

    /**
     * The current Visual Theme and Appearance, but painted with a fixed neutral palette instead of the selected accent
     * theme. Used for the cards of the Themes tab, which must look the same whichever theme is active. Cached.
     */
    public Theme neutral() {
        VisualSurface s = visual.surface();
        int rev = appearance.revision();
        if (neutralTheme != null && s == neutralSurface && rev == neutralRevision) return neutralTheme;
        neutralSurface = s;
        neutralRevision = rev;
        neutralTheme = new ResolvedTheme(SurfaceTint.apply(s, NEUTRAL_PALETTE), NEUTRAL_PALETTE, appearance.panelOpacity(),
            appearance.cornerRadius(), appearance.animationSpeed());
        return neutralTheme;
    }

    /** A Visual Theme's own surface painted with the current accent (miniatures in Settings); cached per palette. */
    public VisualSurface styled(VisualTheme theme) {
        AccentPalette p = accent.palette();
        if (p != previewPalette) {
            previews.clear();
            previewPalette = p;
        }
        return previews.computeIfAbsent(theme, t -> SurfaceTint.apply(t.surface(), p));
    }
}
