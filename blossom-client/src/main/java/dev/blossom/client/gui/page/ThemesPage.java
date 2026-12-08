package dev.blossom.client.gui.page;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.ThemeGridLayout;
import dev.blossom.client.gui.theme.AccentTheme;
import dev.blossom.client.gui.theme.Contrast;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Icons;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.ScrollArea;
import dev.blossom.client.gui.ui.TabPage;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;

import java.util.ArrayList;
import java.util.List;

/**
 * Accent theme grid: two columns of compact cards; the card size is derived from the viewport so exactly four cards
 * (two rows) are visible, more rows scroll inside. Every registered AccentTheme gets a card automatically.
 * A single theme still occupies one cell, never the full width.
 */
public final class ThemesPage extends TabPage {
    private static final float SCROLL_STEP = 14f, ARROW_STEP = 18f, GUTTER = 5f;

    private record Hit(Rect rect, AccentTheme theme) {}

    private final GuiContext ctx;
    private final ScrollArea scroll = new ScrollArea();
    private final List<Hit> hits = new ArrayList<>();

    public ThemesPage(GuiContext ctx) { this.ctx = ctx; }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        hits.clear();
        List<AccentTheme> all = ctx.accentThemes().all();
        float gap = ThemeGridLayout.GAP * u;
        float ch = ThemeGridLayout.cardHeight(bounds.h(), gap);
        scroll.setMetrics(ThemeGridLayout.contentHeight(all.size(), ch, gap), bounds.h());
        float cw = ThemeGridLayout.cardWidth(bounds.w(), gap, scroll.scrollable() ? GUTTER * u : 0f);
        float radius = Panels.radius(t, 4.5f, u);
        float off = scroll.offset(f);
        Theme neutral = ctx.themes().neutral();   // the cards keep one look, whichever accent theme is selected

        c.pushClip(bounds);
        for (int i = 0; i < all.size(); i++) {
            Rect card = new Rect(ThemeGridLayout.cellX(i, bounds.x(), cw, gap), ThemeGridLayout.cellY(i, bounds.y(), ch, gap) - off, cw, ch);
            if (card.bottom() < bounds.y() || card.y() > bounds.bottom()) continue;
            drawCard(f, neutral, card, all.get(i), radius);
            hits.add(new Hit(card, all.get(i)));
        }
        c.popClip();
        scroll.drawBar(f, bounds, u);
    }

    /**
     * One card. All surface and text colors come from {@code t} (the neutral theme), so selecting a theme never recolors the
     * cards. The only colored parts are the card's own swatches and, when selected, its own accent as border, ring and label.
     */
    private void drawCard(UiFrame f, Theme t, Rect card, AccentTheme theme, float radius) {
        UiCanvas c = f.canvas();
        boolean selected = ctx.accentThemes().current() == theme;
        boolean hover = f.hovered(card) && bounds.contains(f.mouseX(), f.mouseY());
        float hk = f.anim(theme, "hover", hover, 160f, Easing.CUBIC_OUT);
        float sk = f.anim(theme, "sel", selected, 220f, Easing.CUBIC_OUT);
        int own = theme.palette().accent();
        Panels.card(c, t, card, radius, hk, 0f);
        if (sk > 0.01f) c.border(card, CornerRadii.of(radius), c.hairline() * 2f, Color.mulAlpha(own, 0.9f * sk));

        float pad = 8f * u, ir = 4.6f * u;
        float icx = card.right() - pad - ir, icy = card.y() + pad + ir;
        float nameW = Math.max(0f, icx - ir - 3f * u - (card.x() + pad));
        c.textMid(c.fit(f.tr(theme.nameKey()), 6.8f * u, FontStyle.BOLD, nameW), card.x() + pad, icy, 6.8f * u, t.textPrimary(), FontStyle.BOLD);

        // selection indicator: radio ring that fills with the card's own accent and a check mark; the label sits under the name
        c.ring(icx, icy, ir, c.hairline() * 1.4f, Color.lerp(t.textMuted(), own, Math.max(sk, hk)));
        if (sk > 0.01f) {
            c.pushAlpha(sk);
            c.circle(icx, icy, ir, own);
            Icons.draw(c, "check", icx, icy, ir * 1.3f, Contrast.onColor(own));
            String label = c.fit(f.tr("themes.selected"), 5f * u, FontStyle.BOLD, card.w() - 2f * pad);
            c.textMid(label, card.x() + pad, icy + 8.5f * u, 5f * u, Contrast.ensure(own, t.card() | 0xFF000000, 3.0), FontStyle.BOLD);
            c.popAlpha();
        }

        // five color swatches fill the bottom of the cell; they grow slightly on hover
        int[] colors = theme.palette().asArray();
        float sgap = 3.5f * u;
        float sw = Math.min(Math.min((card.w() - 2f * pad - (colors.length - 1) * sgap) / colors.length, card.h() * 0.34f), 17f * u);
        float rowW = colors.length * sw + (colors.length - 1) * sgap;
        float sx0 = card.x() + pad + Math.max(0f, (card.w() - 2f * pad - rowW) / 2f);
        float sy = card.bottom() - pad - sw;
        for (int i = 0; i < colors.length; i++) {
            float grow = sw * 0.09f * hk;
            Rect r = new Rect(sx0 + i * (sw + sgap) - grow, sy - grow, sw + 2f * grow, sw + 2f * grow);
            CornerRadii rad = CornerRadii.of(r.w() * 0.28f);
            c.fill(r, rad, colors[i]);
            c.border(r, rad, c.hairline(), Color.mulAlpha(t.textPrimary(), 0.22f));
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || !bounds.contains(x, y)) return false;
        for (Hit h : hits) {
            if (h.rect().contains(x, y)) {
                ctx.setAccentTheme(h.theme().id());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!bounds.contains(x, y)) return false;
        scroll.scrollBy((float) (-vertical) * SCROLL_STEP * u);
        return true;
    }

    /** Up/Down, Page Up/Down, Home/End scroll the grid. */
    @Override public boolean keyPressed(int key, int scancode, int modifiers) { return scroll.scrollKey(key, ARROW_STEP * u, bounds.h() * 0.8f); }
}
