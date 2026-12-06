package dev.blossom.client.gui.layout;

/**
 * Pure layout of the menu window. All metrics are authored in "design units" at u = 1 and multiplied by
 * the scale u, which is derived from the GUI-scaled screen size so the window keeps its proportions.
 * Design size 357 x 227: the reference (695 x 453 px window, measured at half size) was 348 x 227; the sidebar was widened by 9 units (67 -> 76) and the window by the same amount, so the content area keeps its 281-unit width and the logo fits the sidebar.
 */
public final class MenuLayout {
    public static final float BASE_W = 357f, BASE_H = 227f;
    public static final float MIN_SCALE = 0.75f, MAX_SCALE = 1.75f;
    /** Target share of the screen width / height before clamping. */
    public static final float WIDTH_FRACTION = 0.46f, HEIGHT_FRACTION = 0.62f;
    /** Vertical shift of the window, fraction of screen height. Negative = above the geometric center. */
    public static final float CENTER_SHIFT_Y = -0.025f;
    private static final float SCREEN_MARGIN = 4f;

    public static final float RADIUS = 9f;
    /** Upper bound of the window radius: the player card sits 5 units from the corner and must stay inside the curve. */
    public static final float MAX_RADIUS = 17f;
    public static final float SIDEBAR_W = 76f;
    public static final float HEADER_H = 23f;
    public static final float CONTENT_PAD = 8f;

    /** The logo lives in the sidebar part of the top panel: it must end before the sidebar edge (LOGO_RIGHT_PAD). */
    public static final float LOGO_X = 8f, LOGO_RIGHT_PAD = 6f, LOGO_H = 14f;
    public static final float LOGO_W = SIDEBAR_W - LOGO_X - LOGO_RIGHT_PAD;
    /** Same center line as the search bar, so logo and search sit on one row. */
    public static final float LOGO_CENTER_Y = HEADER_H / 2f;
    public static final float SEARCH_H = 13f, SEARCH_CENTER_Y = 11.5f;

    private final float u;
    private final Rect window, sidebar, header, content, logo, search, title;

    private MenuLayout(float u, Rect window) {
        this.u = u;
        this.window = window;
        float sw = Math.round(SIDEBAR_W * u), hh = Math.round(HEADER_H * u);
        this.sidebar = new Rect(window.x(), window.y(), sw, window.h());
        this.header = new Rect(window.x() + sw, window.y(), window.w() - sw, hh);
        this.content = new Rect(window.x() + sw, window.y() + hh, window.w() - sw, window.h() - hh);
        this.logo = new Rect(window.x() + LOGO_X * u, window.y() + (LOGO_CENTER_Y - LOGO_H / 2f) * u, LOGO_W * u, LOGO_H * u);
        float sh = SEARCH_H * u, pad = CONTENT_PAD * u;
        this.search = new Rect(header.x() + pad, window.y() + SEARCH_CENTER_Y * u - sh / 2f, header.w() - 2f * pad, sh);
        this.title = new Rect(header.x() + pad, header.y(), header.w() - 2f * pad, hh);
    }

    /**
     * @param screenW GUI-scaled screen width
     * @param screenH GUI-scaled screen height
     * @param slideUnits extra downward offset in design units (open animation); 0 at rest
     */
    public static MenuLayout compute(int screenW, int screenH, float slideUnits) {
        float fit = Math.min((screenW - 2f * SCREEN_MARGIN) / BASE_W, (screenH - 2f * SCREEN_MARGIN) / BASE_H);
        float want = Math.min(screenW * WIDTH_FRACTION / BASE_W, screenH * HEIGHT_FRACTION / BASE_H);
        float u = Math.min(Math.min(Math.max(want, MIN_SCALE), MAX_SCALE), fit);
        u = Math.max(u, 0.25f);

        float w = Math.round(BASE_W * u), h = Math.round(BASE_H * u);
        float x = Math.round((screenW - w) / 2f);
        float y = (screenH - h) / 2f + CENTER_SHIFT_Y * screenH;
        y = Math.max(SCREEN_MARGIN, Math.min(y, screenH - h - SCREEN_MARGIN));
        y = Math.round(y + slideUnits * u);
        return new MenuLayout(u, new Rect(x, y, w, h));
    }

    public float u() { return u; }
    public float radius() { return RADIUS * u; }
    public Rect window() { return window; }
    public Rect sidebar() { return sidebar; }
    public Rect header() { return header; }
    public Rect content() { return content; }
    public Rect logo() { return logo; }
    /** Search field: spans the header above the module list. */
    public Rect search() { return search; }
    /** Page title area of the header (tabs without a search field). */
    public Rect title() { return title; }
}
