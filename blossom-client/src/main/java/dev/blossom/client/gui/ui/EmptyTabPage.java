package dev.blossom.client.gui.ui;

import dev.blossom.render.mc.text.FontStyle;

/** Placeholder content: a localized title and subtitle, centered. No fake modules. */
public final class EmptyTabPage extends TabPage {
    private static final float TITLE_SIZE = 7.5f, SUB_SIZE = 5.5f, GAP = 3f;

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        String title = f.tr("content.empty.title"), sub = f.tr("content.empty.subtitle");
        float ts = TITLE_SIZE * u, ss = SUB_SIZE * u, gap = GAP * u;
        float cy = bounds.centerY();
        float titleW = c.width(title, ts, FontStyle.BOLD), subW = c.width(sub, ss, FontStyle.REGULAR);
        c.textMid(title, bounds.centerX() - titleW / 2f, cy - (ss / 2f + gap / 2f), ts, f.theme().textSecondary(), FontStyle.BOLD);
        c.textMid(sub, bounds.centerX() - subW / 2f, cy + (ts / 2f + gap / 2f), ss, f.theme().textMuted(), FontStyle.REGULAR);
    }
}
