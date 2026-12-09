package dev.blossom.client.gui.page;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.input.KeyNames;
import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.SettingsMetrics;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.ModuleSearch;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ColorSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Icons;
import dev.blossom.client.gui.ui.KeyBindPopup;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.ScrollArea;
import dev.blossom.client.gui.ui.TabPage;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.client.gui.ui.ValueEditor;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * One category of modules: one module per row, each row the full width of the area. Left click toggles the
 * module, right click expands/collapses its settings (only modules that really have settings can expand).
 * Inside the settings a left click on a mode (rotation, shader, ...) cycles it, a right click opens a small list to pick an option.
 * While a search query is active the page shows the matches from ALL categories instead.
 * Arrow Up/Down scroll the list; clicking the number of a slider setting lets you type its value.
 * A key setting (Activate Key) shows its bind in a pill; a click on the row slides out the bind window
 * ({@link KeyBindPopup}): click the key there, then press any keyboard key to rebind.
 */
public final class ModuleListPage extends TabPage {
    private static final float NAME_SIZE = 6.4f, DESC_SIZE = 4.9f, LABEL_SIZE = 5.4f, CHIP_SIZE = 4.6f;
    private static final float TOGGLE_W = 15f, TOGGLE_H = 8f, GUTTER = 5f, SCROLL_STEP = 14f, ARROW_STEP = 18f;

    private static final class RowState { boolean expanded; }
    private record Row(Rect header, ModuleDescriptor module, RowState state) {}
    private record SettingHit(Rect rect, Rect track, Rect value, Setting<?> setting) {}

    private final GuiContext ctx;
    private final ModuleCategory category;
    private final ScrollArea scroll = new ScrollArea();
    private final Map<ModuleDescriptor, RowState> states = new IdentityHashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private final List<SettingHit> hits = new ArrayList<>();
    private final ValueEditor editor = new ValueEditor();
    private final KeyBindPopup keyPopup;
    /** Set while drawing: the row that owns the open bind window is on screen and expanded. Otherwise the window closes. */
    private boolean keyAnchored;
    private NumberSetting dragging;
    private Rect dragTrack;

    // Right click on a mode setting opens this small list (left click still cycles to the next option).
    private ModeSetting popupSetting;
    private Rect popupAnchor = Rect.EMPTY;
    private Object popupKey = new Object();
    private Rect popupBox = Rect.EMPTY;
    private final List<Rect> popupItems = new ArrayList<>();
    private String cachedQuery;
    private int cachedRevision = -1;
    private List<ModuleDescriptor> cached = List.of();

    public ModuleListPage(GuiContext ctx, ModuleCategory category) {
        this.ctx = ctx;
        this.category = category;
        this.keyPopup = new KeyBindPopup(ctx::modulesChanged);
    }

    @Override public boolean showsSearch() { return true; }

    @Override public boolean capturesKeys() { return editor.active() || keyPopup.waiting(); }

    @Override public void blur() { dragging = null; editor.commit(); closePopup(); keyPopup.close(); }

    /** A list or the bind window is open: rows below do not react to the mouse. */
    private boolean overlayOpen() { return popupSetting != null || keyPopup.isOpen(); }

    private void closePopup() {
        popupSetting = null;
        popupBox = Rect.EMPTY;
        popupItems.clear();
    }

    private RowState state(ModuleDescriptor m) { return states.computeIfAbsent(m, k -> new RowState()); }

    private List<ModuleDescriptor> visibleModules() {
        String q = ctx.search().query();
        int rev = ctx.modules().revision();
        if (!q.equals(cachedQuery) || rev != cachedRevision) {
            cachedQuery = q;
            cachedRevision = rev;
            cached = ctx.search().active() ? ModuleSearch.filter(ctx.modules().all(), q) : ctx.modules().modules(category);
            scroll.scrollBy(-1_000_000f);   // a new result set starts at the top
            keyPopup.close();
        }
        return cached;
    }

    // ---------------------------------------------------------------- render
    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        List<ModuleDescriptor> list = visibleModules();
        boolean searching = ctx.search().active();
        rows.clear();
        hits.clear();
        popupItems.clear();
        popupBox = Rect.EMPTY;
        keyAnchored = false;

        if (dragging != null) {
            if (!RawInput.leftMouseDown()) dragging = null; else updateDrag(f.mouseX());
        }
        if (list.isEmpty()) {
            keyPopup.close();
            drawEmpty(f, searching);
            return;
        }

        float gap = SettingsMetrics.CARD_GAP * u;
        float radius = Panels.radius(t, 4.5f, u);
        float cardW = bounds.w() - GUTTER * u;
        float[] heights = new float[list.size()];
        float content = 0f;
        for (int i = 0; i < heights.length; i++) {
            ModuleDescriptor m = list.get(i);
            RowState st = state(m);
            float k = f.anim(st, "expand", st.expanded, 200f, Easing.CUBIC_OUT);
            heights[i] = SettingsMetrics.cardHeight(m.settings(), k) * u;
            content += heights[i] + (i > 0 ? gap : 0f);
        }
        scroll.setMetrics(content, bounds.h());

        float y = bounds.y() - scroll.offset(f);
        c.pushClip(bounds);
        for (int i = 0; i < heights.length; i++) {
            Rect card = new Rect(bounds.x(), y, cardW, heights[i]);
            if (card.bottom() >= bounds.y() && card.y() <= bounds.bottom()) {
                drawRow(f, card, list.get(i), state(list.get(i)), searching, radius);
            }
            y += heights[i] + gap;
        }
        c.popClip();
        scroll.drawBar(f, bounds, u);
        drawPopup(f);
        if (keyPopup.isOpen() && !keyAnchored) keyPopup.close();   // its row was collapsed or filtered away
        keyPopup.render(f, bounds, u);   // last: above rows and the mode list; centered on the content area (the list pane)
    }

    private void drawEmpty(UiFrame f, boolean searching) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float maxW = bounds.w() - 8f * u;
        float cy = bounds.centerY();
        if (searching) {
            String msg = c.fit(f.fmt("search.empty", ctx.search().query().trim()), 6.4f * u, FontStyle.BOLD, maxW);
            c.textMid(msg, bounds.centerX() - c.width(msg, 6.4f * u, FontStyle.BOLD) / 2f, cy, 6.4f * u, t.textSecondary(), FontStyle.BOLD);
        } else {
            String title = c.fit(f.tr("modules.empty.title"), 7f * u, FontStyle.BOLD, maxW);
            String sub = c.fit(f.tr("modules.empty.subtitle"), 5.2f * u, FontStyle.REGULAR, maxW);
            c.textMid(title, bounds.centerX() - c.width(title, 7f * u, FontStyle.BOLD) / 2f, cy - 4f * u, 7f * u, t.textSecondary(), FontStyle.BOLD);
            c.textMid(sub, bounds.centerX() - c.width(sub, 5.2f * u, FontStyle.REGULAR) / 2f, cy + 4.5f * u, 5.2f * u, t.textMuted(), FontStyle.REGULAR);
        }
    }

    private void drawRow(UiFrame f, Rect card, ModuleDescriptor m, RowState st, boolean searching, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Rect header = new Rect(card.x(), card.y(), card.w(), SettingsMetrics.HEADER_H * u);
        boolean hover = !overlayOpen() && f.hovered(header) && bounds.contains(f.mouseX(), f.mouseY());
        float hk = f.anim(st, "hover", hover, 140f, Easing.CUBIC_OUT);
        float on = f.anim(st, "on", m.enabled(), 180f, Easing.CUBIC_OUT);
        float k = f.anim(st, "expand", st.expanded, 200f, Easing.CUBIC_OUT);
        Panels.card(c, t, card, radius, hk, on * 0.8f);

        boolean hasSettings = !m.settings().isEmpty();
        float pad = 6f * u;
        float right = header.right() - pad;
        if (hasSettings) {
            Icons.chevron(c, right - 2.5f * u, header.centerY(), 5f * u, k, Color.lerp(t.textMuted(), t.accentText(), Math.max(hk, k)));
            right -= 8f * u;
        }
        Rect toggle = new Rect(right - TOGGLE_W * u, header.centerY() - TOGGLE_H * u / 2f, TOGGLE_W * u, TOGGLE_H * u);
        Panels.toggle(c, t, toggle, on);

        float textRight = toggle.x() - 5f * u;
        if (searching) {
            String cat = f.tr(m.category().nameKey());
            float cs = CHIP_SIZE * u, cw = c.width(cat, cs, FontStyle.REGULAR) + 6f * u;
            Rect chip = new Rect(textRight - cw, header.centerY() - 3.4f * u, cw, 6.8f * u);
            c.fill(chip, CornerRadii.of(chip.h() / 2f), t.accentSoft());
            c.textCentered(cat, chip, cs, t.accentText(), FontStyle.REGULAR);
            textRight = chip.x() - 4f * u;
        }
        float textX = card.x() + pad, avail = Math.max(0f, textRight - textX);
        String name = c.fit(m.name(), NAME_SIZE * u, FontStyle.BOLD, avail);
        String desc = m.description().isEmpty() ? "" : c.fit(f.trOr(m.description()), DESC_SIZE * u, FontStyle.REGULAR, avail);
        float nameY = desc.isEmpty() ? header.centerY() : header.y() + 7.4f * u;
        c.textMid(name, textX, nameY, NAME_SIZE * u, Color.lerp(t.textPrimary(), t.accentText(), on * 0.35f), FontStyle.BOLD);
        if (!desc.isEmpty()) c.textMid(desc, textX, header.y() + 14f * u, DESC_SIZE * u, t.textMuted(), FontStyle.REGULAR);
        rows.add(new Row(header, m, st));

        if (hasSettings && k > 0.002f) drawSettings(f, card, header, m, k, radius);
    }

    private void drawSettings(UiFrame f, Rect card, Rect header, ModuleDescriptor m, float k, float radius) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float panelH = SettingsMetrics.panelHeight(m.settings()) * u;
        Rect panel = new Rect(card.x() + SettingsMetrics.PANEL_INSET * u, header.bottom(), card.w() - 2f * SettingsMetrics.PANEL_INSET * u, panelH);
        c.pushClip(card);
        c.pushAlpha(k);
        Panels.sunken(c, t, panel, radius * 0.75f);
        float y = panel.y() + SettingsMetrics.PANEL_PAD * u;
        for (Setting<?> s : m.settings()) {
            float rh = SettingsMetrics.rowHeight(s) * u;
            drawSetting(f, new Rect(panel.x() + 4f * u, y, panel.w() - 8f * u, rh), s, k > 0.6f);
            y += rh + SettingsMetrics.ROW_GAP * u;
        }
        c.popAlpha();
        c.popClip();
    }

    private void drawSetting(UiFrame f, Rect row, Setting<?> s, boolean interactive) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float size = LABEL_SIZE * u;
        String label = f.trOr(s.nameKey());
        boolean hover = interactive && !overlayOpen() && f.hovered(row) && bounds.contains(f.mouseX(), f.mouseY());
        float hk = f.anim(s, "hover", hover, 120f, Easing.CUBIC_OUT);
        int labelColor = Color.lerp(t.textSecondary(), t.textPrimary(), hk);

        if (s instanceof BooleanSetting b) {
            Rect tg = new Rect(row.right() - 11f * u, row.centerY() - 3f * u, 11f * u, 6f * u);
            c.textMid(c.fit(label, size, FontStyle.REGULAR, tg.x() - row.x() - 4f * u), row.x(), row.centerY(), size, labelColor, FontStyle.REGULAR);
            Panels.toggle(c, t, tg, f.anim(b, "on", b.value(), 160f, Easing.CUBIC_OUT));
            if (interactive) hits.add(new SettingHit(row, null, null, s));
        } else if (s instanceof NumberSetting n) {
            String value = n.display();
            float vw = c.width(value, size, FontStyle.BOLD);
            float vwMin = Math.max(vw, 12f * u);
            Rect valueRect = new Rect(row.right() - vwMin - 3f * u, row.y(), vwMin + 3f * u, 8.6f * u);
            if (editor.isEditing(n)) {
                float fw = Math.max(26f * u, vw + 12f * u);
                Rect box = new Rect(row.right() - fw, row.y() + 0.2f * u, fw, 8f * u);
                c.textMid(c.fit(label, size, FontStyle.REGULAR, row.w() - fw - 6f * u), row.x(), row.y() + 4.5f * u, size, labelColor, FontStyle.REGULAR);
                editor.place(box, u);
                editor.render(f);
                valueRect = box;
            } else {
                c.textMid(c.fit(label, size, FontStyle.REGULAR, row.w() - vw - 6f * u), row.x(), row.y() + 4.5f * u, size, labelColor, FontStyle.REGULAR);
                float vk = f.anim(n, "value.hover", interactive && f.hovered(valueRect) && bounds.contains(f.mouseX(), f.mouseY()), 120f, Easing.CUBIC_OUT);
                c.textMid(value, row.right() - vw, row.y() + 4.5f * u, size, Color.lerp(t.accentText(), t.textPrimary(), vk * 0.5f), FontStyle.BOLD);
            }
            Rect track = new Rect(row.x() + 2.5f * u, row.y() + 12.2f * u, row.w() - 5f * u, 2.4f * u);
            float thumb = f.anim(n, "frac", Math.max(0f, Math.min(1f, n.fraction())), 70f, Easing.CUBIC_OUT);   // the knob glides to the snapped value
            Panels.slider(c, t, track, thumb, Math.max(hk, dragging == n ? 1f : 0f));
            if (interactive) hits.add(new SettingHit(row, track, valueRect, s));
        } else if (s instanceof ModeSetting m) {
            String value = f.trOr(m.selected().labelKey());
            float maxPill = row.w() * 0.55f;
            String shown = c.fit(value, size, FontStyle.BOLD, maxPill - 8f * u);
            float pw = c.width(shown, size, FontStyle.BOLD) + 8f * u;
            Rect pill = new Rect(row.right() - pw, row.centerY() - 3.6f * u, pw, 7.2f * u);
            c.textMid(c.fit(label, size, FontStyle.REGULAR, pill.x() - row.x() - 4f * u), row.x(), row.centerY(), size, labelColor, FontStyle.REGULAR);
            c.fill(pill, CornerRadii.of(pill.h() / 2f), Color.lerp(t.accentSoft(), t.selection(), hk * 0.6f));
            c.textCentered(shown, pill, size, t.accentText(), FontStyle.BOLD);
            if (interactive) hits.add(new SettingHit(row, null, pill, s));
        } else if (s instanceof ColorSetting cs) {
            String value = ColorSetting.hex(cs.rgb());
            boolean editing = editor.isEditing(cs);
            float vw = c.width(value, size, FontStyle.BOLD);
            float pw = editing ? Math.max(34f * u, vw + 12f * u) : vw + 8f * u;
            Rect pill = new Rect(row.right() - pw, row.centerY() - 3.6f * u, pw, 7.2f * u);
            float sw = 6f * u;
            Rect swatch = new Rect(pill.x() - sw - 2.5f * u, row.centerY() - sw / 2f, sw, sw);
            c.textMid(c.fit(label, size, FontStyle.REGULAR, swatch.x() - row.x() - 4f * u), row.x(), row.centerY(), size, labelColor, FontStyle.REGULAR);
            c.fill(swatch, CornerRadii.of(sw / 2f), 0xFF000000 | cs.rgb());
            if (editing) {
                editor.place(new Rect(pill.x(), row.centerY() - 4f * u, pill.w(), 8f * u), u);
                editor.render(f);
            } else {
                c.fill(pill, CornerRadii.of(pill.h() / 2f), Color.lerp(t.accentSoft(), t.selection(), hk * 0.6f));
                c.textCentered(value, pill, size, t.accentText(), FontStyle.BOLD);
            }
            if (interactive) hits.add(new SettingHit(row, null, pill, s));
        } else if (s instanceof KeySetting ks) {
            boolean editing = keyPopup.isOpen() && keyPopup.setting() == ks;
            String value = editing && keyPopup.waiting() ? f.tr("bind.press") : ks.bound() ? KeyNames.name(ks.key()) : f.tr("bind.none");
            float maxPill = row.w() * 0.55f;
            String shown = c.fit(value, size, FontStyle.BOLD, maxPill - 8f * u);
            float pw = Math.max(c.width(shown, size, FontStyle.BOLD) + 8f * u, 14f * u);
            Rect pill = new Rect(row.right() - pw, row.centerY() - 3.6f * u, pw, 7.2f * u);
            c.textMid(c.fit(label, size, FontStyle.REGULAR, pill.x() - row.x() - 4f * u), row.x(), row.centerY(), size, labelColor, FontStyle.REGULAR);
            float ek = f.anim(ks, "editing", editing, 140f, Easing.CUBIC_OUT);
            c.fill(pill, CornerRadii.of(pill.h() / 2f), Color.lerp(t.accentSoft(), t.selection(), Math.max(hk, ek) * 0.6f));
            c.textCentered(shown, pill, size, t.accentText(), FontStyle.BOLD);
            if (keyPopup.isOpen() && keyPopup.setting() == ks && interactive) keyAnchored = true;
            if (interactive) hits.add(new SettingHit(row, null, pill, s));
        }
    }

    // ---------------------------------------------------------------- mode list (right click)
    /**
     * The list of a mode setting, drawn above everything else of the page. Up to 8 options form one column; longer lists
     * (the 26 letters of Activate Key) are split into columns of at most 8 rows. It opens under the pill, right-aligned
     * to it, flips above it when there is no room below, and is kept inside the page area.
     */
    private void drawPopup(UiFrame f) {
        if (popupSetting == null) return;
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        List<ModeSetting.Option> options = popupSetting.options();
        float size = LABEL_SIZE * u, itemH = 8f * u, pad = 2.2f * u, gap = 0.6f * u;
        int rowsPerCol = 8;
        int cols = (options.size() + rowsPerCol - 1) / rowsPerCol;
        int rows = Math.min(options.size(), rowsPerCol);
        String[] labels = new String[options.size()];
        float itemW = cols > 1 ? 11f * u : 24f * u;
        for (int i = 0; i < labels.length; i++) {
            labels[i] = f.trOr(options.get(i).labelKey());
            itemW = Math.max(itemW, c.width(labels[i], size, FontStyle.BOLD) + 9f * u);
        }
        itemW = Math.min(itemW, Math.max(12f * u, (bounds.w() - 2f * pad) / cols));
        float w = cols * itemW + 2f * pad, h = rows * (itemH + gap) - gap + 2f * pad;

        float x = popupAnchor.right() - w;
        float y = popupAnchor.bottom() + 1.5f * u;
        if (y + h > bounds.bottom()) y = popupAnchor.y() - 1.5f * u - h;   // no room below: open upwards
        x = Math.max(bounds.x(), Math.min(x, bounds.right() - w));
        y = Math.max(bounds.y(), Math.min(y, bounds.bottom() - h));
        popupBox = new Rect(x, y, w, h);

        float k = f.animFrom(popupKey, "open", 0f, 1f, 110f, Easing.CUBIC_OUT);
        c.pushAlpha(k);
        float radius = Panels.radius(t, 3.4f, u);
        Panels.window(c, t, popupBox, radius, u);
        int selected = popupSetting.index();
        float itemRadius = Panels.radius(t, 2.2f, u);
        for (int i = 0; i < options.size(); i++) {
            int col = i / rowsPerCol, row = i % rowsPerCol;
            Rect item = new Rect(x + pad + col * itemW, y + pad + row * (itemH + gap), itemW, itemH);
            popupItems.add(item);
            boolean hover = f.hovered(item);
            float hk = f.anim(popupKey, "item" + i, hover, 90f, Easing.CUBIC_OUT);
            boolean on = i == selected;
            if (on) c.fill(item, CornerRadii.of(itemRadius), t.accentSoft());
            else if (hk > 0.01f) c.fill(item, CornerRadii.of(itemRadius), Color.mulAlpha(t.hover(), hk * 2f));
            int color = on ? t.accentText() : Color.lerp(t.textSecondary(), t.textPrimary(), hk);
            String shown = c.fit(labels[i], size, on ? FontStyle.BOLD : FontStyle.REGULAR, itemW - 4f * u);
            c.textMid(shown, item.centerX() - c.width(shown, size, on ? FontStyle.BOLD : FontStyle.REGULAR) / 2f, item.centerY(), size, color,
                on ? FontStyle.BOLD : FontStyle.REGULAR);
        }
        c.popAlpha();
    }

    // ---------------------------------------------------------------- input
    private void updateDrag(double mouseX) {
        if (dragging == null || dragTrack == null || dragTrack.w() <= 0f) return;
        double before = dragging.value();
        dragging.setFraction((float) ((mouseX - dragTrack.x()) / dragTrack.w()));
        if (dragging.value() != before) ctx.modulesChanged();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (keyPopup.mouseClicked(x, y, button)) return true;
        if (popupSetting != null) {
            ModeSetting open = popupSetting;
            for (int i = 0; i < popupItems.size(); i++) {
                if (!popupItems.get(i).contains(x, y)) continue;
                if (button == 0) {
                    open.select(i);
                    ctx.modulesChanged();
                    closePopup();
                }
                return true;   // a click on the list never reaches the rows below it
            }
            boolean inBox = popupBox.contains(x, y);
            closePopup();
            if (button == 0 || inBox) return true;   // click-away only closes; a right click elsewhere may open another list
        }
        if (editor.mouseClicked(x, y, button)) return true;   // a click outside the field has applied the edit and falls through
        if (!bounds.contains(x, y)) return false;
        for (SettingHit h : hits) {
            if (!h.rect().contains(x, y)) continue;
            Setting<?> s = h.setting();
            if (s instanceof BooleanSetting b) {
                if (button != 0) return false;
                b.toggle();
                ctx.modulesChanged();
                return true;
            }
            if (s instanceof NumberSetting n) {
                if (button == 0 && h.value().contains(x, y)) {
                    dragging = null;
                    editor.open(n, n.display(), v -> {
                        double before = n.value();
                        n.set(v);
                        if (n.value() != before) ctx.modulesChanged();
                    });
                    return true;
                }
                if (button != 0 || y < h.rect().y() + 7f * u) return false;
                dragging = n;
                dragTrack = h.track();
                updateDrag(x);
                return true;
            }
            if (s instanceof ColorSetting cs) {
                if (button != 0) return false;
                closePopup();
                dragging = null;
                editor.openText(cs, ColorSetting.hex(cs.rgb()), ColorSetting::allowedChar, text -> {
                    OptionalInt v = ColorSetting.parse(text);   // invalid text changes nothing
                    if (v.isPresent() && v.getAsInt() != cs.rgb()) {
                        cs.set(v.getAsInt());
                        ctx.modulesChanged();
                    }
                });
                return true;
            }
            if (s instanceof KeySetting ks) {
                if (button != 0 && button != 1) return false;
                closePopup();
                keyPopup.open(ks);   // left or right click anywhere on the row
                return true;
            }
            if (s instanceof ModeSetting m) {
                if (button == 0) {
                    m.next();
                    ctx.modulesChanged();
                } else if (button == 1) {
                    popupSetting = m;
                    popupAnchor = h.value();
                    popupKey = new Object();   // restarts the open animation
                } else return false;
                return true;
            }
        }
        for (Row r : rows) {
            if (!r.header().contains(x, y)) continue;
            if (button == 0) {
                r.module().setEnabled(!r.module().enabled());
                ctx.modulesChanged();
                return true;
            }
            if (button == 1) {
                if (!r.module().settings().isEmpty()) r.state().expanded = !r.state().expanded;
                return true;
            }
            return false;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (dragging == null) return false;
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!bounds.contains(x, y)) return false;
        closePopup();   // the list is anchored to the row, so it would drift away from it
        keyPopup.close();
        scroll.scrollBy((float) (-vertical) * SCROLL_STEP * u);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (keyPopup.keyPressed(key, scancode, modifiers)) return true;   // capture first: any key may be the new bind
        if (popupSetting != null) {
            closePopup();
            if (key == GLFW.GLFW_KEY_ESCAPE) return true;
        }
        if (editor.active()) return editor.keyPressed(key, scancode, modifiers);
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            scroll.scrollBy((key == GLFW.GLFW_KEY_DOWN ? 1f : -1f) * ARROW_STEP * u);   // key repeat keeps it going while held
            return true;
        }
        return false;
    }

    @Override public boolean charTyped(int codePoint) { return keyPopup.charTyped(codePoint) || editor.charTyped(codePoint); }
}
