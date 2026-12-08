package dev.blossom.visuals.hud.element;

import dev.blossom.visuals.hud.HudFrame;
import dev.blossom.visuals.hud.HudPainter;
import dev.blossom.visuals.hud.HudState;
import dev.blossom.visuals.hud.HudText;
import dev.blossom.visuals.hud.core.Smooth;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.List;
import java.util.Locale;

/** Top-center rounded watermark (reference layout): user, logo, FPS, ping on row 1; TPS and BPS on row 2. */
public final class WatermarkElement extends HudElement {
    private static final float FONT = 8f, ICON = 9f, GAP_IT = 4f, GAP = 10f, PAD_X = 12f, PAD_Y = 7f, ROW_H = 11f, ROW_GAP = 4f, RADIUS = 11f;

    private record Item(String icon, String text, float width) {}

    private List<Item> row1 = List.of(), row2 = List.of();
    private final Smooth width = new Smooth();
    private long builtMs = Long.MIN_VALUE / 2;
    private float targetW;

    private static final long REBUILD_MS = 100L;

    public WatermarkElement() { super("watermark", "Watermark", "Ватермарка"); }

    @Override public boolean wantsDraw(HudFrame f) { return true; }

    @Override public boolean avoidsBossBar() { return true; }

    @Override public double[] defaults(float scaledW, float scaledH, float sw, float sh) { return new double[] { 0.5, 4.0 / sh }; }

    private static Item item(String icon, String text) {
        float w = (icon == null ? 0f : ICON + (text.isEmpty() ? 0f : GAP_IT)) + HudText.width(text, FONT);
        return new Item(icon, text, w);
    }

    private static float rowWidth(List<Item> row) {
        float w = 0f;
        for (Item i : row) w += i.width();
        return w + GAP * Math.max(0, row.size() - 1);
    }

    @Override
    public void update(HudFrame f) {
        if (f.nowMs() - builtMs >= REBUILD_MS) { builtMs = f.nowMs(); rebuild(f); }
        w = Math.max(targetW, width.update(targetW, f.dt(), 14f));
        h = PAD_Y * 2f + ROW_H * 2f + ROW_GAP;
    }

    private void rebuild(HudFrame f) {
        ClientPlayNetworkHandler nh = f.mc().getNetworkHandler();
        PlayerListEntry me = nh == null ? null : nh.getPlayerListEntry(f.player().getUuid());
        String ping = me == null ? "--" : Integer.toString(me.getLatency());
        float tps = HudState.TPS.get(f.nowNs());
        String tpsText = Float.isNaN(tps) ? "--" : String.format(Locale.ROOT, "%.1f", tps);
        row1 = List.of(
            item("user", f.player().getName().getString()),
            item("logo", ""),
            item("fps", f.mc().getCurrentFps() + " FPS"),
            item("ping", ping + " ms"));
        row2 = List.of(
            item("tps", tpsText + " TPS"),
            item("bps", String.format(Locale.ROOT, "%.1f", HudState.SPEED.get()) + " BPS"));
        targetW = Math.max(rowWidth(row1), rowWidth(row2)) + PAD_X * 2f;
    }

    @Override
    public void draw(HudPainter p, HudFrame f) {
        var c = p.colors();
        p.panel(0, 0, w, h, RADIUS);
        drawRow(p, row1, PAD_Y, c.accent(), c.text());
        drawRow(p, row2, PAD_Y + ROW_H + ROW_GAP, c.accent(), c.text());
    }

    private void drawRow(HudPainter p, List<Item> row, float y, int iconColor, int textColor) {
        float x = (w - rowWidth(row)) / 2f;
        for (Item i : row) {
            float tx = x;
            if (i.icon() != null) {
                p.vicon(i.icon(), x, y + (ROW_H - ICON) / 2f, ICON, iconColor);
                tx += ICON + (i.text().isEmpty() ? 0f : GAP_IT);
            }
            p.text(i.text(), tx, y + 1.5f, FONT, textColor);
            x += i.width() + GAP;
        }
    }
}
