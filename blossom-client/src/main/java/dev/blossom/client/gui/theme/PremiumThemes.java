package dev.blossom.client.gui.theme;

import java.util.List;

/**
 * Accent themes taken from premium_themes.xlsx (17 rows, sheet "Themes"). The file lists five colors per theme;
 * some rows run dark to light, some light to dark. {@link AccentPalette} is always
 * (background, secondary, accent, lightAccent, highlight) with the DARK colors first, because the menu paints its
 * window, sidebar and cards with Background/Secondary ({@link SurfaceTint}) and light text on top. A row that is listed
 * light to dark is therefore reversed here (marked "reversed" in the comments); the colors themselves are unchanged.
 * Every row of the file is strictly monotonic in luminance (checked in GuiSelfTest), so the order is unambiguous.
 * Ids are the lower-case file names with non-alphanumerics replaced by '-'; the display name key is {@code theme.<id>}.
 */
public final class PremiumThemes {
    private PremiumThemes() {}

    public static final List<AccentTheme> ALL = List.of(
        // #1 Alpine Mist; file colors 1..5: #F4F7F6 #D6E4E0 #A9C5BE #6E9A93 #2F4F4C (reversed)
        theme("alpine-mist", 0xFF2F4F4C, 0xFF6E9A93, 0xFFA9C5BE, 0xFFD6E4E0, 0xFFF4F7F6),
        // #2 Amber Dusk; file colors 1..5: #FBF1E4 #F2C98F #D98E4A #8A4B2A #3B2319 (reversed)
        theme("amber-dusk", 0xFF3B2319, 0xFF8A4B2A, 0xFFD98E4A, 0xFFF2C98F, 0xFFFBF1E4),
        // #3 Antique Rose; file colors 1..5: #F8EFEC #E8C9C2 #C99A93 #8E5F5C #4A3233 (reversed)
        theme("antique-rose", 0xFF4A3233, 0xFF8E5F5C, 0xFFC99A93, 0xFFE8C9C2, 0xFFF8EFEC),
        // #4 Ash & Cream; file colors 1..5: #FAF8F4 #E6E1D8 #BDB6AA #7E786E #33302C (reversed)
        theme("ash-cream", 0xFF33302C, 0xFF7E786E, 0xFFBDB6AA, 0xFFE6E1D8, 0xFFFAF8F4),
        // #5 Blush Quartz; file colors 1..5: #FDF6F4 #F3DCD8 #E2B4B0 #B9807C #5E4145 (reversed)
        theme("blush-quartz", 0xFF5E4145, 0xFFB9807C, 0xFFE2B4B0, 0xFFF3DCD8, 0xFFFDF6F4),
        // #6 Bordeaux Gold; file colors 1..5: #3D0C1E #6B1E33 #9E3B4C #C9A45C #F3E9D2
        theme("bordeaux-gold", 0xFF3D0C1E, 0xFF6B1E33, 0xFF9E3B4C, 0xFFC9A45C, 0xFFF3E9D2),
        // #7 Champagne Graphite; file colors 1..5: #F7F0E3 #E3D3B8 #B8A483 #6B6258 #2C2A28 (reversed)
        theme("champagne-graphite", 0xFF2C2A28, 0xFF6B6258, 0xFFB8A483, 0xFFE3D3B8, 0xFFF7F0E3),
        // #8 Coral Sand; file colors 1..5: #FFF4EC #FBD4BE #F29E7E #C4644F #6B3A32 (reversed)
        theme("coral-sand", 0xFF6B3A32, 0xFFC4644F, 0xFFF29E7E, 0xFFFBD4BE, 0xFFFFF4EC),
        // #9 Deep Sapphire; file colors 1..5: #0D1B33 #1D3A66 #3F6EA8 #9DBCE0 #EEF4FB
        theme("deep-sapphire", 0xFF0D1B33, 0xFF1D3A66, 0xFF3F6EA8, 0xFF9DBCE0, 0xFFEEF4FB),
        // #10 Dusty Lavender; file colors 1..5: #F5F2F8 #DCD3E8 #B3A4CF #7F709E #3E3654 (reversed)
        theme("dusty-lavender", 0xFF3E3654, 0xFF7F709E, 0xFFB3A4CF, 0xFFDCD3E8, 0xFFF5F2F8),
        // #11 Emerald Velvet; file colors 1..5: #0F2B23 #1E4D3F #3E8068 #A8D5BE #EEF8F2
        theme("emerald-velvet", 0xFF0F2B23, 0xFF1E4D3F, 0xFF3E8068, 0xFFA8D5BE, 0xFFEEF8F2),
        // #12 Espresso Latte; file colors 1..5: #2A1D16 #5A4032 #8F6B52 #C9A98C #F5EDE3
        theme("espresso-latte", 0xFF2A1D16, 0xFF5A4032, 0xFF8F6B52, 0xFFC9A98C, 0xFFF5EDE3),
        // #13 Forest Moss; file colors 1..5: #17241C #2F4A3A #5E7F66 #A7BFA4 #E8F0E4
        theme("forest-moss", 0xFF17241C, 0xFF2F4A3A, 0xFF5E7F66, 0xFFA7BFA4, 0xFFE8F0E4),
        // #14 Midnight Indigo; file colors 1..5: #0F1729 #1F2F55 #3A5585 #8EA6CF #E9EEF7
        theme("midnight-indigo", 0xFF0F1729, 0xFF1F2F55, 0xFF3A5585, 0xFF8EA6CF, 0xFFE9EEF7),
        // #15 Mint Graphite; file colors 1..5: #1F2326 #3B4349 #6FB8A0 #B8E0D0 #EFF8F4
        theme("mint-graphite", 0xFF1F2326, 0xFF3B4349, 0xFF6FB8A0, 0xFFB8E0D0, 0xFFEFF8F4),
        // #16 Olive Silk; file colors 1..5: #2E3A2A #56684C #9AAA80 #D5DCC0 #F4F2E6
        theme("olive-silk", 0xFF2E3A2A, 0xFF56684C, 0xFF9AAA80, 0xFFD5DCC0, 0xFFF4F2E6),
        // #17 Warm Gold; file colors 1..5: #3A2E1A #7D6330 #C9A24F #E8D7A8 #FFFBF2
        theme("warm-gold", 0xFF3A2E1A, 0xFF7D6330, 0xFFC9A24F, 0xFFE8D7A8, 0xFFFFFBF2),
        // Midnight Noel; dark-to-light order: midnight blue, evergreen, cranberry, gold, warm ivory
        theme("midnight-noel", 0xFF0B1426, 0xFF14382F, 0xFF8E1F2F, 0xFFD4AF6A, 0xFFF4EBD9)
    );

    private static AccentTheme theme(String id, int background, int secondary, int accent, int lightAccent, int highlight) {
        return new AccentTheme(id, "theme." + id, new AccentPalette(background, secondary, accent, lightAccent, highlight));
    }
}
