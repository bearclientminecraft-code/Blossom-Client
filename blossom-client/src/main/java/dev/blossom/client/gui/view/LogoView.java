package dev.blossom.client.gui.view;

import dev.blossom.client.gui.layout.GlyphGeometry;
import dev.blossom.client.gui.layout.LogoLayout;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiComponent;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.mc.text.FontStyle;

/**
 * "[B] Blossom Client": the decorative letter B in Blacksword (plain glyph, painted with the accent color of the active theme), then the product
 * name in the UI font. Both are centered on the same line by glyph geometry, not by font line boxes. If the real
 * text is wider than the rectangle (other font metrics, other language of the brand) both parts shrink together
 * by {@link LogoLayout#fit}, so nothing is cut and the proportions stay.
 */
public final class LogoView extends UiComponent {
    public static final String BRAND = "Blossom Client";

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        float cy = bounds.centerY();

        // unscaled metrics of the two parts, then one common factor so the whole mark fits the rectangle it was given
        float bs0 = LogoLayout.B_SIZE * u, ts0 = LogoLayout.TITLE_SIZE * u, gap0 = LogoLayout.GAP * u;
        float inkW0 = (GlyphGeometry.BLACKSWORD_B_INK_RIGHT_EM - GlyphGeometry.BLACKSWORD_B_INK_LEFT_EM) * bs0;
        float textW0 = c.width(BRAND, ts0, FontStyle.BOLD);
        float k = LogoLayout.fit(bounds.w(), inkW0, gap0, textW0).scale();

        float bs = bs0 * k, ts = ts0 * k, gap = gap0 * k;
        float bTop = cy + GlyphGeometry.BLACKSWORD_B_INK_CENTER_EM * bs - c.ascent(UiCanvas.FONT_LOGO, bs, FontStyle.REGULAR);
        float bX = bounds.x() - GlyphGeometry.BLACKSWORD_B_INK_LEFT_EM * bs;   // ink starts at bounds.x
        c.text(UiCanvas.FONT_LOGO, "B", bX, bTop, bs, f.theme().accentText(), FontStyle.REGULAR);

        float inkW = inkW0 * k;
        c.textMid(BRAND, bounds.x() + inkW + gap, cy, ts, f.theme().textPrimary(), FontStyle.BOLD);
    }
}
