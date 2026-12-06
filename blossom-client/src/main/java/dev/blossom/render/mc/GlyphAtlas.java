package dev.blossom.render.mc;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.blossom.render.core.GlyphMetrics;
import dev.blossom.render.core.ShelfPacker;
import dev.blossom.render.mc.text.FontFamily;
import dev.blossom.render.mc.text.FontStyle;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Glyph cache for one (family, style, physical pixel size). Glyphs are rasterized on demand by
 * java.awt at the exact physical size (so text stays crisp at any GUI scale), packed into 1024^2
 * RGBA pages (white + coverage alpha), and uploaded at most once per page per frame. All metrics are
 * in physical pixels.
 */
public final class GlyphAtlas implements AutoCloseable, GlyphMetrics {
    public static final int PAGE_SIZE = 1024;
    public static final int MAX_PAGES = 8;

    public record Glyph(int page, float u0, float v0, float u1, float v1, int w, int h,
                        float bearingX, float bearingY, float advance) {
        public boolean visible() { return page >= 0 && w > 0 && h > 0; }
    }

    private static final class Page {
        final NativeImage image = new NativeImage(NativeImage.Format.RGBA, PAGE_SIZE, PAGE_SIZE, true);
        final NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "blossom glyph page", image);
        final ShelfPacker packer = new ShelfPacker(PAGE_SIZE, PAGE_SIZE, 1);
        boolean dirty;
    }

    private final Font font;
    private final FontRenderContext frc = new FontRenderContext(null, true, true);
    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final Map<Long, Float> kerning = new HashMap<>();
    private final List<Page> pages = new ArrayList<>();
    private final float ascent, descent, leading;
    private boolean warnedFull;
    long lastUsedFrame;

    public GlyphAtlas(FontFamily family, FontStyle style, int pixelSize) {
        this.font = family.derive(style, pixelSize);
        LineMetrics lm = font.getLineMetrics("Hgyp\u0419\u0434", frc);
        this.ascent = (float) Math.ceil(lm.getAscent());
        this.descent = (float) Math.ceil(lm.getDescent());
        this.leading = Math.round(lm.getLeading());
    }

    public Glyph glyph(int cp) {
        Glyph g = glyphs.get(cp);
        return g != null ? g : rasterize(cp);
    }

    /** Pre-rasterizes a range so first use does not hitch (e.g. ASCII + Cyrillic). */
    public void warm(int fromInclusive, int toInclusive) {
        for (int cp = fromInclusive; cp <= toInclusive; cp++) glyph(cp);
    }

    private Glyph rasterize(int cp) {
        int source = cp;
        if (cp > 0x20 && !font.canDisplay(cp)) source = font.canDisplay('?') ? '?' : cp;
        String s = new String(Character.toChars(source));
        GlyphVector gv = font.createGlyphVector(frc, s);
        float advance = (float) gv.getGlyphMetrics(0).getAdvanceX();
        Rectangle b = gv.getPixelBounds(frc, 0f, 0f);
        Glyph g;
        if (b.width <= 0 || b.height <= 0) {
            g = new Glyph(-1, 0, 0, 0, 0, 0, 0, 0, 0, advance);
        } else {
            b.grow(1, 1);
            g = pack(gv, b, advance);
        }
        glyphs.put(cp, g);
        return g;
    }

    private Glyph pack(GlyphVector gv, Rectangle b, float advance) {
        int[] xy = new int[2];
        int pageIndex = -1;
        for (int i = pages.size() - 1; i >= 0 && i >= pages.size() - 2; i--) {
            if (pages.get(i).packer.pack(b.width, b.height, xy)) { pageIndex = i; break; }
        }
        if (pageIndex < 0) {
            if (pages.size() >= MAX_PAGES) {
                if (!warnedFull) {
                    warnedFull = true;
                    BlossomLog.LOG.warn("Glyph atlas full ({} pages); further new glyphs are skipped", MAX_PAGES);
                }
                return new Glyph(-1, 0, 0, 0, 0, 0, 0, 0, 0, advance);
            }
            pages.add(new Page());
            pageIndex = pages.size() - 1;
            if (!pages.get(pageIndex).packer.pack(b.width, b.height, xy)) {
                return new Glyph(-1, 0, 0, 0, 0, 0, 0, 0, 0, advance); // glyph larger than a page
            }
        }
        BufferedImage img = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g2.setColor(java.awt.Color.WHITE);
            g2.drawGlyphVector(gv, -b.x, -b.y);
        } finally {
            g2.dispose();
        }
        Page page = pages.get(pageIndex);
        for (int py = 0; py < b.height; py++) {
            for (int px = 0; px < b.width; px++) {
                int a = img.getRGB(px, py) >>> 24;
                page.image.setColorArgb(xy[0] + px, xy[1] + py, (a << 24) | 0x00FFFFFF);
            }
        }
        page.dirty = true;
        float inv = 1f / PAGE_SIZE;
        return new Glyph(pageIndex, xy[0] * inv, xy[1] * inv, (xy[0] + b.width) * inv, (xy[1] + b.height) * inv,
            b.width, b.height, b.x, -b.y, advance);
    }

    /** Uploads dirty pages. Call after layout and before the GUI is rendered. */
    public void flush() {
        for (Page p : pages) {
            if (p.dirty) {
                p.texture.upload();
                p.dirty = false;
            }
        }
    }

    public GpuTextureView view(int page) { return pages.get(page).texture.getGlTextureView(); }
    public net.minecraft.client.gl.GpuSampler sampler(int page) { return pages.get(page).texture.getSampler(); }
    public int pageCount() { return pages.size(); }
    public int glyphCount() { return glyphs.size(); }

    @Override public float advance(int cp) { return glyph(cp).advance(); }

    @Override
    public float kerning(int prev, int cp) {
        long key = ((long) prev << 32) | (cp & 0xFFFFFFFFL);
        Float cached = kerning.get(key);
        if (cached != null) return cached;
        String pair = new String(Character.toChars(prev)) + new String(Character.toChars(cp));
        GlyphVector gv = font.createGlyphVector(frc, pair);
        float k = 0f;
        if (gv.getNumGlyphs() == 2) k = (float) gv.getGlyphPosition(1).getX() - advance(prev);
        kerning.put(key, k);
        return k;
    }

    @Override public float ascent() { return ascent; }
    @Override public float descent() { return descent; }
    @Override public float leading() { return leading; }

    @Override
    public void close() {
        for (Page p : pages) p.texture.close();
        pages.clear();
        glyphs.clear();
        kerning.clear();
    }
}
