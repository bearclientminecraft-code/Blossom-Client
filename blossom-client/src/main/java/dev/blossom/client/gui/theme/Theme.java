package dev.blossom.client.gui.theme;

/**
 * The only color source for components: a per-frame snapshot that combines the active Visual Theme (surfaces,
 * text, borders, glass) with the active Accent Theme (accent colors). Colors are ARGB ints.
 * Components must not hardcode colors; they ask this interface.
 */
public interface Theme {
    // ---- from the Visual Theme ----
    float glassAmount();          // 0 flat .. 1 Liquid Glass
    float radiusScale();          // theme roundness x the user's Corner Radius setting
    float animationSpeed();       // user's Animation Speed 0..2 (1 = normal, 0 = no animations); durations are divided by it
    int windowFlat();
    int glassTint();
    int sidebarSurface();
    int divider();
    int windowBorder();
    int shadow();
    int card();
    int cardHover();
    int cardBorder();
    int fieldFill();
    int sunken();
    int textPrimary();
    int textSecondary();
    int textMuted();
    int toggleOffTrack();
    int toggleKnobOff();
    int danger();

    // ---- from the Accent Theme (always checked against the surface for contrast) ----
    int accent();                 // fills, indicators, borders (may be low contrast as TEXT on light surfaces)
    int accentText();             // accent guaranteed readable as text on the window surface
    int accentSoft();             // translucent accent wash (chips, soft highlights)
    int onAccent();               // text/icon color on top of a solid accent fill
    int knobOn();
    int selection();              // active tab / selected item fill
    int selectionBorder();
    int hover();                  // hover wash
    int highlight();              // decorative (scrollbar, small marks)
    int highlightStrong();        // highlight guaranteed visible as a glyph on the window surface
    int secondary();
    int background();
    int lightAccent();
}
