package dev.blossom.client.gui.layout;

/**
 * Two-column card grid shared by the Themes and Config tabs. The card height is derived from the viewport so exactly
 * {@link #VISIBLE_ROWS} rows (= {@link #VISIBLE} cards) fill it; further rows scroll. A card never spans both columns,
 * even when it is the only one. Pure geometry, no Minecraft types.
 */
public final class ThemeGridLayout {
    public static final int COLUMNS = 2;
    public static final int VISIBLE_ROWS = 2;
    public static final int VISIBLE = COLUMNS * VISIBLE_ROWS;
    public static final float GAP = 5f;   // design units

    private ThemeGridLayout() {}

    /** Height of one card so that {@link #VISIBLE_ROWS} rows and their gaps fill {@code viewH}. */
    public static float cardHeight(float viewH, float gap) { return Math.max(0f, (viewH - (VISIBLE_ROWS - 1) * gap) / VISIBLE_ROWS); }

    /** Width of one card; {@code reservedRight} is the room kept free for the scroll bar (0 when nothing scrolls). */
    public static float cardWidth(float viewW, float gap, float reservedRight) {
        return Math.max(0f, (viewW - reservedRight - (COLUMNS - 1) * gap) / COLUMNS);
    }

    public static int rows(int count) { return count <= 0 ? 0 : (count + COLUMNS - 1) / COLUMNS; }

    public static float contentHeight(int count, float cardH, float gap) {
        int rows = rows(count);
        return rows == 0 ? 0f : rows * cardH + (rows - 1) * gap;
    }

    /** Column of the card with this index (0 = left). */
    public static int column(int index) { return index % COLUMNS; }

    /** Row of the card with this index. */
    public static int row(int index) { return index / COLUMNS; }

    /** Left edge of the card with this index. */
    public static float cellX(int index, float originX, float cardW, float gap) { return originX + column(index) * (cardW + gap); }

    /** Top edge of the card with this index before scrolling (add the scroll offset yourself). */
    public static float cellY(int index, float originY, float cardH, float gap) { return originY + row(index) * (cardH + gap); }
}
