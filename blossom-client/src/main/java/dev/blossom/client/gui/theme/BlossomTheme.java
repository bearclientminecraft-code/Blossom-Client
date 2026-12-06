package dev.blossom.client.gui.theme;

/** Blossom Theme. Palette values are exactly the ones specified for the client. */
public final class BlossomTheme {
    public static final int BACKGROUND   = 0xFF2A1A1E;   // Background Accent #2A1A1E
    public static final int SECONDARY    = 0xFF5A2F3E;   // Secondary         #5A2F3E
    public static final int ACCENT       = 0xFFD9739A;   // Accent            #D9739A
    public static final int LIGHT_ACCENT = 0xFFF2B8C6;   // Light Accent      #F2B8C6
    public static final int HIGHLIGHT    = 0xFFE8C27A;   // Highlight         #E8C27A

    public static final AccentTheme THEME = new AccentTheme("blossom", "theme.blossom",
        new AccentPalette(BACKGROUND, SECONDARY, ACCENT, LIGHT_ACCENT, HIGHLIGHT));

    private BlossomTheme() {}
}
