package dev.blossom.client.gui.page;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.ThemeGridLayout;
import dev.blossom.client.gui.profile.ConfigName;
import dev.blossom.client.gui.profile.ProfileStore;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.ScrollArea;
import dev.blossom.client.gui.ui.TabPage;
import dev.blossom.client.gui.ui.TextInput;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Config tab: create a config from the current state (name field + Create), and a two-column grid of compact cards
 * (four visible, more rows scroll) where each entry can be loaded, overwritten with the current state, or deleted
 * (delete asks for a second click). Damaged files are listed and flagged; they can only be deleted. The result of
 * every action is shown below the name field. One config is one cell, never the full width.
 */
public final class ConfigPage extends TabPage {
    private static final float FIELD_H = 13f, STATUS_H = 9f, GUTTER = 5f, SCROLL_STEP = 14f, ARROW_STEP = 18f;
    private static final long CONFIRM_MS = 3000L, STATUS_MS = 6000L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private enum Kind { LOAD, SAVE, DELETE }
    private record Hit(Rect rect, Kind kind, String name) {}

    private final GuiContext ctx;
    private final TextInput input = new TextInput("config.name_placeholder", ConfigName.MAX_LENGTH,
        ConfigName::allowedChar, null, true);
    private final ScrollArea scroll = new ScrollArea();
    private final List<Hit> hits = new ArrayList<>();
    private Rect createButton = Rect.EMPTY;
    private Rect listView = Rect.EMPTY;
    private List<ProfileStore.Entry> entries = List.of();
    private String confirmName;
    private long confirmUntil;
    private String statusKey = "", statusDetail = "";
    private boolean statusOk;
    private long statusAt;

    public ConfigPage(GuiContext ctx) {
        this.ctx = ctx;
        input.onEnter(this::create);
    }

    @Override public void onShow() { refresh(); }
    @Override public boolean capturesKeys() { return input.focused(); }
    @Override public void blur() { input.setFocused(false); }

    private void refresh() { entries = ctx.listConfigs(); }

    private void report(GuiContext.Outcome o) {
        statusKey = o.messageKey();
        statusDetail = o.detail();
        statusOk = o.ok();
        statusAt = System.currentTimeMillis();
    }

    private void create() {
        GuiContext.Outcome o = ctx.createConfig(input.text());
        report(o);
        if (o.ok()) input.clear();
        refresh();
    }

    @Override
    protected void onLayout() {
        float h = FIELD_H * u, createW = 34f * u;
        input.layout(new Rect(bounds.x(), bounds.y(), bounds.w() - createW - 4f * u, h), u);
        createButton = new Rect(bounds.right() - createW, bounds.y(), createW, h);
    }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        hits.clear();
        long now = System.currentTimeMillis();
        float radius = Panels.radius(t, 4.5f, u);

        input.render(f);
        float ch = f.anim(this, "create.hover", f.hovered(createButton), 140f, Easing.CUBIC_OUT);
        int ct = Panels.button(c, t, createButton, Panels.controlRadius(t, createButton.h(), u), ch, Panels.ButtonStyle.PRIMARY);
        c.textCentered(c.fit(f.tr("config.create"), 5.6f * u, FontStyle.BOLD, createButton.w() - 4f * u), createButton, 5.6f * u, ct, FontStyle.BOLD);

        // status line
        float sy = bounds.y() + FIELD_H * u + 2f * u;
        if (!statusKey.isEmpty() && now - statusAt < STATUS_MS) {
            float fade = Math.min(1f, (STATUS_MS - (now - statusAt)) / 800f);
            String msg = c.fit(f.fmt(statusKey, statusDetail), 5.2f * u, FontStyle.REGULAR, bounds.w());
            c.pushAlpha(fade);
            c.textMid(msg, bounds.x() + 3f * u, sy + STATUS_H * u / 2f, 5.2f * u, statusOk ? t.accentText() : t.danger(), FontStyle.REGULAR);
            c.popAlpha();
        }

        // list: two columns, exactly four cards visible
        float listY = sy + STATUS_H * u + 1f * u;
        Rect view = new Rect(bounds.x(), listY, bounds.w(), Math.max(0f, bounds.bottom() - listY));
        listView = view;
        float gap = ThemeGridLayout.GAP * u;
        float cardH = ThemeGridLayout.cardHeight(view.h(), gap);
        scroll.setMetrics(ThemeGridLayout.contentHeight(entries.size(), cardH, gap), view.h());
        if (confirmName != null && now > confirmUntil) confirmName = null;

        if (entries.isEmpty()) {
            String msg = f.tr("config.empty");
            c.textMid(msg, view.centerX() - c.width(msg, 6f * u, FontStyle.REGULAR) / 2f, view.centerY(), 6f * u, t.textMuted(), FontStyle.REGULAR);
            return;
        }
        float cw = ThemeGridLayout.cardWidth(view.w(), gap, scroll.scrollable() ? GUTTER * u : 0f);
        float off = scroll.offset(f);
        c.pushClip(view);
        for (int i = 0; i < entries.size(); i++) {
            Rect card = new Rect(ThemeGridLayout.cellX(i, view.x(), cw, gap), ThemeGridLayout.cellY(i, view.y(), cardH, gap) - off, cw, cardH);
            if (card.bottom() >= view.y() && card.y() <= view.bottom()) drawCard(f, card, view, entries.get(i), radius);
        }
        c.popClip();
        scroll.drawBar(f, view, u);
    }

    private void drawCard(UiFrame f, Rect card, Rect view, ProfileStore.Entry e, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        boolean hover = f.hovered(card) && view.contains(f.mouseX(), f.mouseY());
        float hk = f.anim(e.name().toLowerCase(), "row.hover", hover, 140f, Easing.CUBIC_OUT);
        Panels.card(c, t, card, radius, hk, 0f);

        float pad = 7f * u, avail = Math.max(0f, card.w() - 2f * pad);
        c.textMid(c.fit(e.name(), 6.6f * u, FontStyle.BOLD, avail), card.x() + pad, card.y() + pad + 3.5f * u, 6.6f * u, t.textPrimary(), FontStyle.BOLD);
        String sub = e.valid() ? (e.modifiedMillis() > 0 ? DATE.format(Instant.ofEpochMilli(e.modifiedMillis())) : "") : f.tr("config.corrupted");
        if (!sub.isEmpty()) {
            c.textMid(c.fit(sub, 4.8f * u, FontStyle.REGULAR, avail), card.x() + pad, card.y() + pad + 12f * u, 4.8f * u, e.valid() ? t.textMuted() : t.danger(), FontStyle.REGULAR);
        }

        // buttons share the bottom row of the cell: Load | Save | Delete (a damaged file only has Delete)
        List<Kind> kinds = e.valid() ? List.of(Kind.LOAD, Kind.SAVE, Kind.DELETE) : List.of(Kind.DELETE);
        float bgap = 3f * u, bh = Math.min(11f * u, card.h() * 0.26f), size = 5.2f * u;
        float bw = (avail - (kinds.size() - 1) * bgap) / kinds.size();
        float by = card.bottom() - pad - bh;
        for (int i = 0; i < kinds.size(); i++) {
            Kind k = kinds.get(i);
            boolean confirming = k == Kind.DELETE && e.name().equals(confirmName);
            String label = f.tr(confirming ? "config.confirm_delete" : switch (k) {
                case LOAD -> "config.load";
                case SAVE -> "config.save";
                case DELETE -> "config.delete";
            });
            Rect b = new Rect(card.x() + pad + i * (bw + bgap), by, bw, bh);
            float bk = f.anim(e.name().toLowerCase() + ":" + k, "btn", f.hovered(b) && view.contains(f.mouseX(), f.mouseY()), 120f, Easing.CUBIC_OUT);
            Panels.ButtonStyle style = k == Kind.DELETE ? Panels.ButtonStyle.DANGER : k == Kind.LOAD ? Panels.ButtonStyle.PRIMARY : Panels.ButtonStyle.SECONDARY;
            int text = Panels.button(c, t, b, Panels.controlRadius(t, bh, u), confirming ? 1f : bk, style);
            c.textCentered(c.fit(label, size, FontStyle.BOLD, bw - 3f * u), b, size, text, FontStyle.BOLD);
            hits.add(new Hit(b, k, e.name()));
        }
    }

    // ---- input ----
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (input.mouseClicked(x, y, button)) return true;
        if (button != 0) return false;
        if (createButton.contains(x, y)) {
            create();
            return true;
        }
        for (Hit h : hits) {
            if (!h.rect().contains(x, y) || !listView.contains(x, y)) continue;
            switch (h.kind()) {
                case LOAD -> report(ctx.loadConfig(h.name()));
                case SAVE -> {
                    report(ctx.saveConfigAs(h.name()));
                    refresh();
                }
                case DELETE -> {
                    if (h.name().equals(confirmName)) {
                        report(ctx.deleteConfig(h.name()));
                        confirmName = null;
                        refresh();
                    } else {
                        confirmName = h.name();
                        confirmUntil = System.currentTimeMillis() + CONFIRM_MS;
                    }
                }
            }
            return true;
        }
        confirmName = null;
        return false;
    }

    /** The name field gets the keys while it is focused; otherwise Up/Down, Page Up/Down, Home/End scroll the list. */
    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (input.keyPressed(key, scancode, modifiers)) return true;
        return !input.focused() && scroll.scrollKey(key, ARROW_STEP * u, listView.h() * 0.8f);
    }
    @Override public boolean charTyped(int codePoint) { return input.charTyped(codePoint); }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!bounds.contains(x, y)) return false;
        scroll.scrollBy((float) (-vertical) * SCROLL_STEP * u);
        return true;
    }
}
