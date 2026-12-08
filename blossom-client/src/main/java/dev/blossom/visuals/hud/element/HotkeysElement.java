package dev.blossom.visuals.hud.element;

import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudHotkeys;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.HudText;
import dev.blossom.visuals.hud.core.Smooth;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Hot-keys panel: header plus one animated row per bound module. */
public final class HotkeysElement extends HudElement {
    private static final float FONT = 8f, ICON = 9f, PAD = 7f, HEAD_H = 18f, ROW_H = 14f, GAP = 8f;
    private static final List<HudHotkeys.Entry> SAMPLE = List.of(
        new HudHotkeys.Entry("Entity Tags", "Z"), new HudHotkeys.Entry("Target Esp", "X"));

    private static final class Row {
        final Smooth a = new Smooth();
        String name, key;
        boolean live = true;
    }

    private final Map<String, Row> rows = new LinkedHashMap<>();
    private final Smooth width = new Smooth();
    private final Smooth height = new Smooth();
    private float rowsH;

    public HotkeysElement() { super("hotkeys", "Hot-keys", "Горячие клавиши"); }

    @Override public boolean wantsDraw(HudFrame f) {
        for (Row r : rows.values()) if (r.live) return true;
        return false;
    }

    @Override public double[] defaults(float sw0, float sh0, float sw, float sh) {
        return new double[] { 1.0 - (sw0 / 2f + 6f) / sw, 0.36 };
    }

    @Override
    public void update(HudFrame f) {
        List<HudHotkeys.Entry> src = new ArrayList<>(HudHotkeys.SOURCE.get());
        if (src.isEmpty() && f.editing()) src = SAMPLE;
        for (Row r : rows.values()) r.live = false;
        for (HudHotkeys.Entry e : src) {
            Row r = rows.computeIfAbsent(e.name(), k -> new Row());
            r.name = e.name(); r.key = e.key(); r.live = true;
        }
        float maxRow = HudText.width(HudText.tr("Горячие клавиши", "Hot-keys"), FONT) + ICON + 14f;
        rowsH = 0f;
        for (Iterator<Row> it = rows.values().iterator(); it.hasNext(); ) {
            Row r = it.next();
            float v = r.a.update(r.live ? 1f : 0f, f.dt(), 14f);
            if (!r.live && v <= 0.01f) { it.remove(); continue; }
            maxRow = Math.max(maxRow, ICON + 5f + HudText.width(r.name, FONT) + GAP + HudText.width(r.key, FONT));
            rowsH += ROW_H * v;
        }
        float tw = maxRow + PAD * 2f;
        w = width.update(tw, f.dt(), 14f);
        h = height.update(HEAD_H + (rows.isEmpty() ? 0f : rowsH + 3f), f.dt(), 30f);
    }

    @Override
    public void draw(HudPainter p, HudFrame f) {
        var c = p.colors();
        p.panel(0, 0, w, h, 7f);
        p.vicon("keys", PAD, (HEAD_H - ICON) / 2f, ICON, c.accent());
        p.fill(PAD + ICON + 4f, 4f, 1f, HEAD_H - 8f, 0f, c.track());
        p.text(HudText.tr("Горячие клавиши", "Hot-keys"), PAD + ICON + 9f, (HEAD_H - FONT) / 2f, FONT, c.text());
        if (rows.isEmpty()) return;
        p.fill(PAD, HEAD_H - 1f, w - PAD * 2f, 1f, 0f, c.track());
        float y = HEAD_H + 2f;
        for (Row r : rows.values()) {
            float v = r.a.get();
            p.alpha(v);
            p.vicon("module", PAD, y + (ROW_H - ICON) / 2f, ICON, c.accent());
            p.text(r.name, PAD + ICON + 5f, y + (ROW_H - FONT) / 2f, FONT, c.text());
            p.textRight(r.key, w - PAD, y + (ROW_H - FONT) / 2f, FONT, c.sub());
            y += ROW_H * v;
        }
        p.alpha(1f);
    }
}
