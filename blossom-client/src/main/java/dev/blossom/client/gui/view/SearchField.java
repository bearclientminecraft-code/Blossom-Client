package dev.blossom.client.gui.view;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.SearchBarLayout;
import dev.blossom.client.gui.module.SearchState;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Icons;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.TextInput;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.Easing;
import org.lwjgl.glfw.GLFW;

/**
 * The module search of the header. Closed it is a small round button with a magnifier; a click grows it to the
 * right into the full search field (placeholder, focus, live filtering). The query lives in the shared
 * {@link SearchState}, so {@code ModuleSearch} and the module pages are untouched.
 * <ul>
 *   <li>clear button (visible while there is text): empties the query, results update at once, the bar stays open;</li>
 *   <li>collapse button, Esc on an empty query, or a click elsewhere on an empty query: back to the circle;</li>
 *   <li>collapsing never deletes the query: a closed circle with an active filter shows an accent dot.</li>
 * </ul>
 * Esc with text first clears it (as before), the next Esc collapses, the next one closes the menu.
 * All colors come from {@link Panels#searchBar} and the {@link Theme}; there is no palette of its own.
 */
public final class SearchField extends TextInput {
    private static final float OPEN_MS = 260f, CLOSE_MS = 200f, PRESS_MS = 90f;

    private final SearchState state;
    private boolean expanded;
    private boolean pressed;
    private float progress;   // expansion actually drawn last frame, 0..1

    public SearchField(SearchState state) {
        super("search.placeholder", SearchState.MAX_LENGTH, cp -> cp >= 32 && cp != 127, null, true);
        this.state = state;
        onChange(() -> state.set(text()));
    }

    // ---------------------------------------------------------------- state
    /** Target state: true after open(), false after collapse(). */
    public boolean expanded() { return expanded; }

    /** Expansion drawn in the last frame: 0 = circle, 1 = full field. */
    public float progress() { return progress; }

    /** Opens the field and gives it focus (typing works at once, even while it is still growing). */
    public void open() {
        expanded = true;
        pressed = false;
        setFocused(true);
    }

    /** Folds back to the circle. The query is kept. */
    public void collapse() {
        expanded = false;
        pressed = false;
        setFocused(false);
    }

    /** Drops focus (clicked elsewhere, tab changed); an empty search folds, a search with text stays open. */
    public void blur() {
        pressed = false;
        setFocused(false);
        if (text().isEmpty()) expanded = false;
    }

    private SearchBarLayout.Geometry geometry() {
        return SearchBarLayout.compute(bounds, progress, !text().isEmpty());
    }

    // ---------------------------------------------------------------- render
    @Override
    public void render(UiFrame f) {
        if (!text().equals(state.query())) setText(state.query());   // external clear/reset
        UiCanvas c = f.canvas();
        Theme t = f.theme();

        float k = f.anim(this, "open", expanded, expanded ? OPEN_MS : CLOSE_MS, Easing.CUBIC_OUT);
        progress = k;
        boolean hasText = !text().isEmpty();
        SearchBarLayout.Geometry g = SearchBarLayout.compute(bounds, k, hasText);

        float hoverK = f.anim(this, "hover", SearchBarLayout.hit(g.bar(), f.mouseX(), f.mouseY()), 140f, Easing.CUBIC_OUT);
        float focusK = f.anim(this, "focus", focused(), 160f, Easing.CUBIC_OUT);
        float pressK = f.anim(this, "press", pressed, PRESS_MS, Easing.CUBIC_OUT);

        // the closed circle dips while pressed; the dip fades out as the field opens
        float scale = 1f - SearchBarLayout.PRESS_SHRINK * pressK * (1f - k);
        Rect bar = SearchBarLayout.scaled(g.bar(), scale);
        Panels.searchBar(c, t, bar, hoverK, focusK, pressK);

        float accentK = Math.max(focusK, hoverK);
        int iconColor = Color.lerp(t.textSecondary(), t.accentText(), accentK);
        float iconCx = bar.x() + bar.h() / 2f;
        Icons.draw(c, "search", iconCx, bar.centerY(), SearchBarLayout.ICON_SIZE * u * scale, iconColor);

        // accent dot: the circle is closed but a query still filters the list
        float dotK = hasText ? 1f - Math.min(1f, k * 2f) : 0f;
        if (dotK > 0.01f) {
            float r = bar.h() * 0.12f;
            c.circle(bar.right() - bar.h() * 0.2f, bar.y() + bar.h() * 0.2f, r, Color.mulAlpha(t.accent(), dotK));
        }

        float contentK = Math.max(0f, Math.min(1f, (k - 0.55f) / 0.45f));
        if (contentK > 0.01f) {
            c.pushAlpha(contentK);
            c.pushClip(bar);
            drawContent(f, g.text());
            if (hasText) drawButton(f, g.clear(), "clear", "clear");
            drawButton(f, g.collapse(), "collapse", "collapse");
            c.popClip();
            c.popAlpha();
        }
    }

    private void drawButton(UiFrame f, Rect b, String animName, String icon) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float hk = f.anim(this, animName, SearchBarLayout.hit(b, f.mouseX(), f.mouseY()) && b.w() > 0f, 120f, Easing.CUBIC_OUT);
        c.circle(b.centerX(), b.centerY(), b.h() * 0.32f, Color.mulAlpha(t.hover(), 0.5f + hk));
        Icons.draw(c, icon, b.centerX(), b.centerY(), 4.4f * u, Color.lerp(t.textSecondary(), t.accentText(), hk));
    }

    // ---------------------------------------------------------------- input
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        SearchBarLayout.Geometry g = geometry();
        if (!expanded) {
            if (!SearchBarLayout.hit(g.bar(), x, y)) return false;
            pressed = true;   // opens on release, so the press animation plays
            return true;
        }
        boolean settled = progress > 0.5f;   // the buttons are not drawn (and not active) before that
        if (settled && g.collapse().contains(x, y)) {
            collapse();
            return true;
        }
        if (settled && g.clear().w() > 0f && g.clear().contains(x, y)) {
            clear();
            setFocused(true);
            return true;
        }
        if (g.bar().contains(x, y)) {
            setFocused(true);
            return true;
        }
        blur();
        return false;   // the click belongs to whatever was hit
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (!pressed) return false;
        pressed = false;
        if (button == 0 && !expanded && SearchBarLayout.hit(geometry().bar(), x, y)) open();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (!focused()) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!text().isEmpty()) clear(); else collapse();
            return true;
        }
        return super.keyPressed(key, scancode, modifiers);
    }
}
