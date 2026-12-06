package dev.blossom.client.gui.view;

import dev.blossom.client.gui.layout.MenuLayout;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.ui.PageRegistry;
import dev.blossom.client.gui.ui.TabPage;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiComponent;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Easing;

/**
 * Hosts the page of the selected tab, clipped to the content area. Every tab switch plays a short fade plus a
 * small upward slide (the page is re-laid out with a shrinking offset while the animation runs).
 */
public final class ContentView extends UiComponent {
    private static final float SLIDE = 5f;   // design units

    private final PageRegistry pages;
    private TabPage page;
    private String tabId = "";
    private float appliedOffset = Float.NaN;

    public ContentView(PageRegistry pages) { this.pages = pages; }

    public void show(String id) {
        String next = id == null ? "" : id;
        if (page != null && next.equals(tabId)) return;
        if (page != null) page.onHide();
        tabId = next;
        page = pages.create(next);   // a new instance per switch, so its animations start from scratch
        appliedOffset = Float.NaN;
        relayoutPage(0f);
        page.onShow();
    }

    public TabPage page() { return page; }

    @Override
    protected void onLayout() {
        appliedOffset = Float.NaN;
        relayoutPage(0f);
    }

    private void relayoutPage(float dy) {
        if (page == null) return;
        page.layout(bounds.inset(MenuLayout.CONTENT_PAD * u).translate(0f, dy), u);
        appliedOffset = dy;
    }

    @Override
    public void render(UiFrame f) {
        if (page == null) return;
        UiCanvas c = f.canvas();
        float k = f.animFrom(page, "enter", 0f, 1f, 220f, Easing.CUBIC_OUT);
        float dy = (1f - k) * SLIDE * u;
        if (Float.isNaN(appliedOffset) || Math.abs(dy - appliedOffset) > 0.01f) relayoutPage(k >= 0.999f ? 0f : dy);
        c.pushClip(bounds);
        c.pushAlpha(k);
        page.render(f);
        c.popAlpha();
        c.popClip();
    }

    public boolean capturesKeys() { return page != null && page.capturesKeys(); }
    public boolean showsSearch() { return page != null && page.showsSearch(); }
    public void blur() { if (page != null) page.blur(); }

    @Override public boolean mouseClicked(double x, double y, int b) { return page != null && page.mouseClicked(x, y, b); }
    @Override public boolean mouseReleased(double x, double y, int b) { return page != null && page.mouseReleased(x, y, b); }
    @Override public boolean mouseScrolled(double x, double y, double h, double v) { return page != null && page.mouseScrolled(x, y, h, v); }
    @Override public boolean keyPressed(int key, int scancode, int mods) { return page != null && page.keyPressed(key, scancode, mods); }
    @Override public boolean charTyped(int cp) { return page != null && page.charTyped(cp); }

    /** Content rectangle available to pages (used by tests/diagnostics). */
    public Rect pageBounds() { return page == null ? Rect.EMPTY : page.bounds(); }
}
