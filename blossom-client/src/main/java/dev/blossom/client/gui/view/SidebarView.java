package dev.blossom.client.gui.view;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.SidebarLayout;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiComponent;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Vertical navigation: group labels and plain text tab rows (no decorative marks in front of the names). The selected
 * tab gets a pill that glides to the new row, an accent border and an accent edge mark; hover fades in smoothly.
 */
public final class SidebarView extends UiComponent {
    private static final float LABEL_SIZE = 4.4f, TAB_SIZE = 6f, PILL_RADIUS = 4f, TEXT_INSET = 5.5f;

    private final TabRegistry tabs;
    private final Consumer<String> onSelect;
    private List<SidebarLayout.Row> rows = List.of();
    private String selected = "";

    public SidebarView(TabRegistry tabs, Consumer<String> onSelect) {
        this.tabs = tabs;
        this.onSelect = onSelect;
    }

    public void setSelected(String id) { this.selected = id == null ? "" : id; }

    @Override
    protected void onLayout() { rows = SidebarLayout.compute(tabs, bounds, u); }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        c.pushClip(bounds);
        float pillRadius = Panels.radius(t, PILL_RADIUS, u) ;

        // Selection pill: animated in sidebar-local y so the open slide does not make it lag behind the rows.
        for (SidebarLayout.Row row : rows) {
            if (row.label() || !row.id().equals(selected)) continue;
            Rect r = row.rect();
            float localY = f.anim(this, "pill.y", r.y() - bounds.y(), 240f, Easing.CUBIC_OUT);
            Rect pill = new Rect(r.x(), bounds.y() + localY, r.w(), r.h());
            CornerRadii rad = CornerRadii.of(pillRadius);
            c.fill(pill, rad, t.selection());
            c.border(pill, rad, c.hairline(), t.selectionBorder());
            c.fill(pill.x() + 0.8f * u, pill.centerY() - 2.6f * u, 1.1f * u, 5.2f * u, CornerRadii.of(0.55f * u), t.accent());
            break;
        }

        for (SidebarLayout.Row row : rows) {
            Rect r = row.rect();
            if (row.label()) {
                String label = c.fit(f.tr(row.nameKey()).toUpperCase(Locale.ROOT), LABEL_SIZE * u, FontStyle.BOLD, r.w() - 4f * u);
                c.textMid(label, r.x() + 3.5f * u, r.centerY(), LABEL_SIZE * u, t.textMuted(), FontStyle.BOLD);
                continue;
            }
            boolean sel = row.id().equals(selected);
            float selK = f.anim(this, "sel:" + row.id(), sel, 220f, Easing.CUBIC_OUT);
            float hover = f.anim(this, "hover:" + row.id(), f.hovered(r) && !sel, 140f, Easing.CUBIC_OUT);
            if (hover > 0.01f) c.fill(r, CornerRadii.of(pillRadius), Color.mulAlpha(t.hover(), hover));

            int textColor = Color.lerp(Color.lerp(t.textSecondary(), t.textPrimary(), hover), t.textPrimary(), selK);
            float tx = r.x() + TEXT_INSET * u;
            c.textMid(c.fit(f.tr(row.nameKey()), TAB_SIZE * u, FontStyle.REGULAR, r.right() - tx - 1.5f * u), tx, r.centerY(), TAB_SIZE * u, textColor, FontStyle.REGULAR);
        }
        c.popClip();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        for (SidebarLayout.Row row : rows) {
            if (!row.label() && row.rect().contains(x, y)) {
                onSelect.accept(row.id());
                return true;
            }
        }
        return false;
    }
}
