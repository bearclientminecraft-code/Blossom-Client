package dev.blossom.render.mc;

import dev.blossom.render.core.Color;
import dev.blossom.render.core.TextLayout;
import dev.blossom.render.mc.state.QuadBatchState;
import dev.blossom.render.mc.text.FontFamily;
import dev.blossom.render.mc.text.FontStyle;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Typography. Text is laid out in physical pixels using glyph metrics rasterized at
 * round(size * guiScale), every glyph origin is snapped to the physical pixel grid, and glyphs are
 * emitted as one QuadBatchState per atlas page. API sizes and returned widths/heights are GUI pixels.
 * The effective size is px/guiScale, which can differ from {@code size} by <1 physical pixel.
 * Y is the TOP of the line box; the baseline is y + ascent.
 */
public final class TextRenderer {
    public static final String DEFAULT_FAMILY = "default";
    private static final long EVICT_AFTER_FRAMES = 600;

    private record AtlasKey(String family, FontStyle style, int px) {}

    private final RenderCore core;
    private final Map<String, FontFamily> families = new HashMap<>();
    private final LinkedHashMap<AtlasKey, GlyphAtlas> atlases = new LinkedHashMap<>(16, 0.75f, true);

    TextRenderer(RenderCore core) { this.core = core; }

    // ---- families ----
    public FontFamily family(String name) {
        return families.computeIfAbsent(name, n -> {
            FontFamily f = FontFamily.load(n, "SansSerif");
            if (f.usesFallback()) {
                BlossomLog.LOG.info("Font family '{}' not found in assets/blossom_render/fonts; using JVM logical font", n);
            }
            return f;
        });
    }

    public void registerFamily(FontFamily family) { families.put(family.name(), family); }

    // ---- frame ----
    void beginFrame(long frame) {
        if (frame % 120 != 0) return;
        for (Iterator<Map.Entry<AtlasKey, GlyphAtlas>> it = atlases.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<AtlasKey, GlyphAtlas> e = it.next();
            if (frame - e.getValue().lastUsedFrame > EVICT_AFTER_FRAMES) {
                core.resources().release(resourceName(e.getKey()));
                it.remove();
            }
        }
    }

    public int atlasCount() { return atlases.size(); }

    // ---- metrics (GUI px) ----
    public float width(String text, float size, FontStyle style) {
        return TextLayout.width(text, atlas(DEFAULT_FAMILY, style, size)) / scale();
    }

    public float lineHeight(float size, FontStyle style) {
        return TextLayout.lineHeight(atlas(DEFAULT_FAMILY, style, size)) / scale();
    }

    /** Same as {@link #width(String, float, FontStyle)} for an explicit family. */
    public float width(String familyName, String text, float size, FontStyle style) {
        return TextLayout.width(text, atlas(familyName, style, size)) / scale();
    }

    public float lineHeight(String familyName, float size, FontStyle style) {
        return TextLayout.lineHeight(atlas(familyName, style, size)) / scale();
    }

    /** Distance from the top of the line box to the baseline, in GUI px (the renderer draws the baseline at y + ascent). */
    public float ascent(String familyName, float size, FontStyle style) {
        return atlas(familyName, style, size).ascent() / scale();
    }

    // ---- drawing ----
    public float draw(Render2D r, String text, float x, float y, float size, int color) {
        return draw(r, DEFAULT_FAMILY, text, x, y, size, color, FontStyle.REGULAR, false);
    }

    public float draw(Render2D r, String text, float x, float y, float size, int color, FontStyle style, boolean shadow) {
        return draw(r, DEFAULT_FAMILY, text, x, y, size, color, style, shadow);
    }

    /** Draws text (supports '\n') and returns the widest line width in GUI px. */
    public float draw(Render2D r, String familyName, String text, float x, float y, float size, int color,
                      FontStyle style, boolean shadow) {
        if (text.isEmpty() || Color.a(color) == 0 || !Float.isFinite(x) || !Float.isFinite(y)) return 0f;
        float scale = scale();
        GlyphAtlas atlas = atlas(familyName, style, size);
        float lineH = TextLayout.lineHeight(atlas);
        float baseX = x * scale;
        float baseY = Math.round(y * scale) + atlas.ascent();

        if (shadow && core.settings().textShadow()) {
            int sc = Color.withAlpha(0, Math.round(Color.a(color) * 0.6f));
            run(r, atlas, text, baseX + 1f, baseY + 1f, lineH, scale, sc);
        }
        run(r, atlas, text, baseX, baseY, lineH, scale, color);
        atlas.flush();
        return TextLayout.width(text, atlas) / scale;
    }

    public float drawCentered(Render2D r, String text, float cx, float y, float size, int color, FontStyle style, boolean shadow) {
        float w = width(text, size, style);
        return draw(r, text, cx - w * 0.5f, y, size, color, style, shadow);
    }

    /** Word-wraps to maxWidth (GUI px). Returns total height in GUI px. */
    public float drawWrapped(Render2D r, String text, float x, float y, float maxWidth, float size, int color, FontStyle style) {
        float scale = scale();
        GlyphAtlas atlas = atlas(DEFAULT_FAMILY, style, size);
        List<String> lines = TextLayout.wrap(text, maxWidth * scale, atlas);
        float lh = TextLayout.lineHeight(atlas) / scale;
        float cy = y;
        for (String line : lines) {
            draw(r, line, x, cy, size, color, style, false);
            cy += lh;
        }
        return lines.size() * lh;
    }

    // ---- internals ----
    private void run(Render2D r, GlyphAtlas atlas, String text, float penStartX, float baselineStart, float lineH,
                     float scale, int color) {
        QuadBatchState batch = null;
        int batchPage = -1;
        float penX = penStartX, baseline = baselineStart;
        int prev = -1;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n') { penX = penStartX; baseline += lineH; prev = -1; continue; }
            if (prev >= 0) penX += atlas.kerning(prev, cp);
            GlyphAtlas.Glyph g = atlas.glyph(cp);
            if (g.visible()) {
                if (batch == null || batchPage != g.page()) {
                    if (batch != null) r.add(batch);
                    batch = new QuadBatchState(BlossomPipelines.TEXTURED,
                        GpuCompat.textureSetup(atlas.view(g.page()), atlas.sampler(g.page())), r.scissor(), color, 0, false);
                    batchPage = g.page();
                }
                float left = Math.round(penX + g.bearingX());
                float top = Math.round(baseline - g.bearingY());
                float[] p = new float[4];
                r.transform(left / scale, top / scale, p, 0);
                r.transform((left + g.w()) / scale, (top + g.h()) / scale, p, 2);
                batch.add(p[0], p[1], p[2], p[3], g.u0(), g.v0(), g.u1(), g.v1());
            }
            penX += g.advance();
            prev = cp;
        }
        if (batch != null) r.add(batch);
    }

    private GlyphAtlas atlas(String familyName, FontStyle style, float size) {
        int px = Math.max(6, Math.round(size * scale()));
        AtlasKey key = new AtlasKey(familyName, style, px);
        GlyphAtlas a = atlases.get(key);
        if (a == null) {
            a = new GlyphAtlas(family(familyName), style, px);
            a.warm(0x20, 0x7E);     // Basic Latin
            a.warm(0x410, 0x44F);   // Cyrillic basic
            a.warm(0x401, 0x401);
            a.warm(0x451, 0x451);
            atlases.put(key, a);
            core.resources().track(resourceName(key), a);
        }
        a.lastUsedFrame = core.frameId();
        return a;
    }

    private static String resourceName(AtlasKey k) { return "atlas:" + k.family() + ":" + k.style() + ":" + k.px(); }

    private static float scale() { return (float) MinecraftClient.getInstance().getWindow().getScaleFactor(); }
}
