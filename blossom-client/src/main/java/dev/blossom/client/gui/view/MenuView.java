package dev.blossom.client.gui.view;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.layout.MenuLayout;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.SidebarLayout;
import dev.blossom.client.gui.nav.TabDefinition;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.PageRegistry;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiComponent;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;
import org.lwjgl.glfw.GLFW;

/**
 * Root of the menu: paints the window chrome through {@link Panels} (so every Visual Theme styles it), and owns
 * the logo, sidebar, header (search field or page title), player card and content host.
 */
public final class MenuView extends UiComponent {
    private static final float OPEN_MS = 220f, OPEN_SLIDE = 10f;

    private final GuiContext ctx;
    private final TabRegistry tabs;
    private final SearchField search;
    private final LogoView logo = new LogoView();
    private final ProfileView profile;
    private final ContentView content;
    private final SidebarView sidebar;

    private int screenW, screenH;
    private Rect laidOutWindow;
    private float laidOutU;
    private Rect titleRect = Rect.EMPTY;
    private String selected = "";

    public MenuView(GuiContext ctx, TabRegistry tabs, PageRegistry pages) {
        this.ctx = ctx;
        this.tabs = tabs;
        this.search = new SearchField(ctx.search());
        this.profile = new ProfileView(ctx.player());
        this.content = new ContentView(pages);
        this.sidebar = new SidebarView(tabs, this::select);
        ctx.search().clear();
        TabDefinition start = tabs.findTab(ctx.config().lastTab());
        if (start == null) start = tabs.firstTab();
        applySelection(start == null ? "" : start.id());
    }

    public String selectedTab() { return selected; }

    /** The header search (tests/diagnostics). */
    public SearchField searchField() { return search; }

    /** The logo rectangle (tests/diagnostics). */
    public Rect logoBounds() { return logo.bounds(); }

    public void setViewport(int w, int h) {
        this.screenW = w;
        this.screenH = h;
    }

    /** True while a text field has focus or a page waits for a key: the menu key must not close the menu then. */
    public boolean capturesKeys() { return search.focused() || content.capturesKeys(); }

    private void select(String id) {
        if (id.equals(selected)) return;
        applySelection(id);
        ctx.setLastTab(id);
    }

    private void applySelection(String id) {
        selected = id;
        sidebar.setSelected(id);
        search.blur();   // drops focus; an empty search folds back to the circle, one with text stays open
        content.show(id);
    }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();

        float open = f.animFrom(this, "open", 0f, 1f, OPEN_MS, Easing.CUBIC_OUT);
        c.beginFrame(open);

        float uNow = MenuLayout.compute(screenW, screenH, 0f).u();
        MenuLayout l = MenuLayout.compute(screenW, screenH, (1f - open) * OPEN_SLIDE);
        if (laidOutWindow == null || !laidOutWindow.equals(l.window()) || laidOutU != uNow) {
            laidOutWindow = l.window();
            laidOutU = uNow;
            relayout(l);
        }

        Rect w = l.window();
        float u = l.u();
        float radius = Math.min(Panels.radius(t, MenuLayout.RADIUS, u), MenuLayout.MAX_RADIUS * u);   // theme roundness x Corner Radius, capped
        float hair = c.hairline();

        Panels.window(c, t, w, radius, u);
        Panels.sidebar(c, t, l.sidebar(), radius);
        c.vLine(l.sidebar().right() - hair, w.y() + 7f * u, w.h() - 14f * u, hair, t.divider());
        c.hLine(l.header().x(), l.header().bottom() - hair, l.header().w() - 8f * u, hair, t.divider());

        logo.render(f);
        sidebar.render(f);
        profile.render(f);
        if (content.showsSearch()) {
            search.render(f);
        } else {
            TabDefinition d = tabs.findTab(selected);
            if (d != null) {
                String title = c.fit(f.tr(d.nameKey()), 7.4f * u, FontStyle.BOLD, titleRect.w());
                c.textMid(title, titleRect.x(), titleRect.centerY(), 7.4f * u, t.textPrimary(), FontStyle.BOLD);
            }
        }
        content.render(f);
    }

    private void relayout(MenuLayout l) {
        float u = l.u();
        logo.layout(l.logo(), u);
        search.layout(l.search(), u);
        titleRect = l.title();
        sidebar.layout(l.sidebar(), u);
        profile.layout(SidebarLayout.profile(l.sidebar(), u), u);
        content.layout(l.content(), u);
    }

    // ---- input: the search field sees clicks first so it can drop focus when the user clicks elsewhere ----
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        boolean searchVisible = content.showsSearch();
        if (searchVisible && search.mouseClicked(x, y, button)) {
            content.blur();
            return true;
        }
        if (sidebar.mouseClicked(x, y, button)) {
            content.blur();
            return true;
        }
        return content.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int b) {
        if (content.showsSearch() && search.mouseReleased(x, y, b)) return true;
        return content.mouseReleased(x, y, b);
    }

    @Override public boolean mouseScrolled(double x, double y, double h, double v) { return content.mouseScrolled(x, y, h, v); }

    @Override
    public boolean keyPressed(int key, int scancode, int mods) {
        if (content.keyPressed(key, scancode, mods)) return true;   // key capture / config name field
        if (content.showsSearch()) {
            if (key == GLFW.GLFW_KEY_F && (mods & GLFW.GLFW_MOD_CONTROL) != 0) {
                search.open();   // Ctrl+F: expand and focus
                return true;
            }
            return search.keyPressed(key, scancode, mods);
        }
        return false;
    }

    @Override
    public boolean charTyped(int cp) {
        if (content.charTyped(cp)) return true;
        return content.showsSearch() && search.charTyped(cp);
    }
}
