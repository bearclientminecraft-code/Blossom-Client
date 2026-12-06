package dev.blossom.render.mc.gui;

import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.core.RenderSettings;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.TextRenderer;
import dev.blossom.render.mc.text.FontStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Visual inspection screen: one card per feature. Open with /blossomrender test (in a world, so the
 * blur has a scene to sample). Buttons toggle effects individually. "CPU" timings measure only the
 * time spent building GUI states on the CPU, not GPU time.
 */
public final class RenderTestScreen extends Screen {
    private static final int BG = 0xF0141621, BORDER = 0xFF2C3045, TEXT = 0xFFE8EAF2, DIM = 0xFF9AA0B8;
    private static final int PINK = 0xFFFF7EB6, BLUE = 0xFF5B8CFF, MINT = 0xFF4FE3C1, GOLD = 0xFFFFC857;
    private static final Identifier ICON = Identifier.of("blossom_render", "textures/icon.png");
    private static final Identifier DIAMOND = Identifier.ofVanilla("textures/item/diamond.png");

    private final long start = System.nanoTime();
    private double cpuMsAvg;

    public RenderTestScreen() { super(Text.literal("Blossom Render Test")); }

    @Override
    protected void init() {
        RenderSettings s = RenderCore.get().settings();
        String[] names = {"Blur", "Glass", "Shadows", "Glow", "Quality", "Close"};
        int w = 64, gap = 4, x = 8;
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(label(names[i], s)), btn -> {
                switch (idx) {
                    case 0 -> s.blur(!s.blur());
                    case 1 -> s.glass(!s.glass());
                    case 2 -> s.shadows(!s.shadows());
                    case 3 -> s.glow(!s.glow());
                    case 4 -> s.quality(s.quality().next());
                    default -> close();
                }
                btn.setMessage(Text.literal(label(names[idx], s)));
            }).dimensions(x, 6, w, 18).build();
            addDrawableChild(b);
            x += w + gap;
        }
    }

    private static String label(String n, RenderSettings s) {
        return switch (n) {
            case "Blur" -> "Blur " + (s.blur() ? "ON" : "OFF");
            case "Glass" -> "Glass " + (s.glass() ? "ON" : "OFF");
            case "Shadows" -> "Shadow " + (s.shadows() ? "ON" : "OFF");
            case "Glow" -> "Glow " + (s.glow() ? "ON" : "OFF");
            case "Quality" -> s.quality().name();
            default -> "Close";
        };
    }

    @Override public boolean shouldPause() { return false; }

    /** No vanilla background, so the scene stays sharp and our own blur is what the glass shows. */
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long t0 = System.nanoTime();
        RenderCore core = RenderCore.get();
        Render2D r = core.render2d();
        float t = (t0 - start) / 1e9f;
        r.begin(context);

        int cols = 4, rows = 3, margin = 8, gap = 6, top = 30;
        float cw = (width - 2f * margin - (cols - 1) * gap) / cols;
        float ch = (height - top - margin - (rows - 1) * gap) / rows;
        for (int i = 0; i < 12; i++) {
            float x = margin + (i % cols) * (cw + gap), y = top + (i / cols) * (ch + gap);
            card(r, x, y, cw, ch, TITLES[i]);
            float ix = x + 8, iy = y + 20, iw = cw - 16, ih = ch - 26;
            switch (i) {
                case 0 -> roundedRects(r, ix, iy, iw, ih);
                case 1 -> circlesArcs(r, ix, iy, iw, ih, t);
                case 2 -> borders(r, ix, iy, iw, ih, t);
                case 3 -> gradients(r, ix, iy, iw, ih);
                case 4 -> shadows(r, ix, iy, iw, ih, t);
                case 5 -> blurDemo(r, x, y, cw, ch, mouseX, mouseY);
                case 6 -> glassDemo(r, ix, iy, iw, ih);
                case 7 -> typography(r, ix, iy, iw, ih);
                case 8 -> textures(r, ix, iy, iw, ih);
                case 9 -> transitions(r, ix, iy, iw, ih, t, mouseX, mouseY);
                case 10 -> clipAndAlpha(r, ix, iy, iw, ih, t);
                default -> stats(r, ix, iy, iw, ih);
            }
        }
        r.end();
        double ms = (System.nanoTime() - t0) / 1e6;
        cpuMsAvg += (ms - cpuMsAvg) * 0.05;
        super.render(context, mouseX, mouseY, delta);
    }

    private static final String[] TITLES = {
        "1 Rounded rects", "2 Circles / arcs / lines", "3 Borders / rotation", "4 Gradients",
        "5 Shadow / glow", "6 Blur (follows cursor)", "7 Glass", "8 Typography",
        "9 Icons / textures", "10 Transitions", "11 Clip / alpha", "12 Stats"};

    private void card(Render2D r, float x, float y, float w, float h, String title) {
        CornerRadii rad = CornerRadii.of(8);
        r.shadow(x, y, w, h, rad, 10, 0, 3, 0x66000000);
        r.roundRect(x, y, w, h, rad, BG);
        r.border(x, y, w, h, rad, 1f, BORDER);
        r.core().text().draw(r, title, x + 8, y + 6, 9f, TEXT, FontStyle.BOLD, false);
    }

    private void roundedRects(Render2D r, float x, float y, float w, float h) {
        float s = Math.min((w - 12) / 4f, (h - 6) / 2f);
        CornerRadii[] radii = {CornerRadii.of(0), CornerRadii.of(6), CornerRadii.of(s / 2), CornerRadii.of(s * 0.25f),
            new CornerRadii(s / 2, 2, s / 2, 2), CornerRadii.top(10), CornerRadii.left(10), new CornerRadii(0, s / 2, 0, s / 2)};
        int[] cols = {PINK, BLUE, MINT, GOLD, PINK, BLUE, MINT, GOLD};
        for (int i = 0; i < 8; i++) r.roundRect(x + (i % 4) * (s + 4), y + (i / 4) * (s + 6), s, s, radii[i], cols[i]);
    }

    private void circlesArcs(Render2D r, float x, float y, float w, float h, float t) {
        float rad = Math.min(h / 2f - 2, w / 5f);
        float cy = y + h / 2f;
        r.circle(x + rad, cy, rad, PINK);
        r.ring(x + rad * 3 + 6, cy, rad, 3f, BLUE);
        float sweep = 40f + 280f * (0.5f + 0.5f * (float) Math.sin(t * 1.5f));
        r.arc(x + rad * 5 + 12, cy, rad, 5f, t * 90f, sweep, MINT);
        r.line(x, y + h - 2, x + w, y + h - 2 - 10 * (float) Math.sin(t), 3f, GOLD);
    }

    private void borders(Render2D r, float x, float y, float w, float h, float t) {
        float s = Math.min(h - 4, w / 4f);
        for (int i = 0; i < 3; i++) {
            r.roundRect(x + i * (s + 6), y, s, s, 8, 0xFF202436);
            r.border(x + i * (s + 6), y, s, s, CornerRadii.of(8), 1 + i, new int[]{PINK, BLUE, MINT}[i]);
        }
        r.rotatedRoundRect(x + 3 * (s + 6) + s * 0.1f, y + s * 0.1f, s * 0.8f, s * 0.8f, 6, t, GOLD);
    }

    private void gradients(Render2D r, float x, float y, float w, float h) {
        float s = (w - 12) / 4f, hh = Math.min(h, s * 1.4f);
        CornerRadii rad = CornerRadii.of(6);
        r.gradientRect(x, y, s, hh, rad, PINK, BLUE, 0f);
        r.gradientRect(x + (s + 4), y, s, hh, rad, MINT, 0xFF1B2A4A, 90f);
        r.gradientRect(x + 2 * (s + 4), y, s, hh, rad, GOLD, PINK, 45f);
        r.cornerGradientRect(x + 3 * (s + 4), y, s, hh, rad, PINK, BLUE, MINT, GOLD);
    }

    private void shadows(Render2D r, float x, float y, float w, float h, float t) {
        float s = Math.min(h - 16, w / 2f - 16);
        float ox = x + 8, oy = y + 8;
        CornerRadii rad = CornerRadii.of(8);
        r.shadow(ox, oy, s, s, rad, 14, 0, 5, 0xCC000000);
        r.roundRect(ox, oy, s, s, rad, 0xFF2A2F47);
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2f);
        float gx = x + w / 2f + 8;
        r.glow(gx, oy, s, s, rad, 6 + 10 * pulse, Color.withAlpha(PINK, 200));
        r.roundRect(gx, oy, s, s, rad, 0xFF2A2F47);
        r.border(gx, oy, s, s, rad, 1.5f, PINK);
    }

    private void blurDemo(Render2D r, float cx, float cy, float cw, float chh, int mx, int my) {
        float w = 120, h = 70;
        CornerRadii rad = CornerRadii.of(14);
        float px = mx - w / 2, py = my - h / 2;
        r.glass(px, py, w, h, rad, 0x40FFFFFF);
        r.border(px, py, w, h, rad, 1f, 0x66FFFFFF);
        TextRenderer tx = r.core().text();
        tx.drawCentered(r, "glass @ cursor", mx, my - 5, 9f, TEXT, FontStyle.REGULAR, true);
        var blur = r.core().blur();
        tx.draw(r, "levels " + blur.levelCount() + ", passes " + blur.passesPerFrame(), cx + 8, cy + 22, 8f, DIM);
        tx.draw(r, "radius " + (int) r.core().settings().blurRadius() + " px (heuristic)", cx + 8, cy + 33, 8f, DIM);
    }

    private void glassDemo(Render2D r, float x, float y, float w, float h) {
        float s = (w - 8) / 3f;
        int[] tints = {0x30FFFFFF, 0x55FF7EB6, 0x555B8CFF};
        for (int i = 0; i < 3; i++) {
            r.glass(x + i * (s + 4), y, s, Math.min(h, s), CornerRadii.of(10), tints[i]);
            r.border(x + i * (s + 4), y, s, Math.min(h, s), CornerRadii.of(10), 1f, 0x55FFFFFF);
        }
    }

    private void typography(Render2D r, float x, float y, float w, float h) {
        TextRenderer t = r.core().text();
        float cy = y;
        cy += t.draw(r, "Blossom 10px", x, cy, 10f, TEXT) > 0 ? t.lineHeight(10f, FontStyle.REGULAR) : 0;
        t.draw(r, "Крупный текст 16", x, cy, 16f, PINK, FontStyle.BOLD, true);
        cy += t.lineHeight(16f, FontStyle.BOLD);
        t.draw(r, "Привет, мир! Ёё Жж Щщ Юю", x, cy, 9f, TEXT, FontStyle.REGULAR, false);
        cy += t.lineHeight(9f, FontStyle.REGULAR);
        t.draw(r, "Italic AVAVA Tolstoy", x, cy, 9f, MINT, FontStyle.ITALIC, false);
        cy += t.lineHeight(9f, FontStyle.ITALIC);
        t.drawWrapped(r, "Съешь ещё этих мягких французских булок, да выпей чаю.", x, cy, w, 8f, DIM, FontStyle.REGULAR);
    }

    private void textures(Render2D r, float x, float y, float w, float h) {
        float s = Math.min(h, 40);
        r.texture(ICON, x, y, s, s, 0xFFFFFFFF);
        r.texture(ICON, x + s + 6, y, s * 0.6f, s * 0.6f, GOLD);
        r.textureRounded(DIAMOND, x + 2 * s + 6, y, s, s, s / 2, 0xFFFFFFFF);
        r.textureRounded(ICON, x + 3 * s + 12, y, s, s, 8, 0xFFB0C8FF);
    }

    private void transitions(Render2D r, float x, float y, float w, float h, float t, int mx, int my) {
        var anim = r.core().animation();
        boolean hover = mx >= x && mx <= x + w && my >= y && my <= y + h;
        float k = anim.animate("test.hover", hover, 220f, Easing.CUBIC_OUT);
        float bw = 40 + (w - 40) * k;
        r.roundRect(x, y, bw, 22, 11, Color.lerp(BLUE, PINK, k));
        r.core().text().draw(r, hover ? "hovered" : "hover me", x + 10, y + 7, 8f, 0xFFFFFFFF);
        boolean on = ((int) (t / 1.5f)) % 2 == 0;
        float sw = anim.animate("test.switch", on, 260f, Easing.BACK_OUT);
        r.roundRect(x, y + 30, 36, 18, 9, Color.lerp(0xFF3A3F58, MINT, Math.min(1f, sw)));
        r.circle(x + 9 + 18 * sw, y + 39, 7, 0xFFFFFFFF);
        float p = (t % 3f) / 3f;
        float eased = Easing.QUAD_IN_OUT.apply(p);
        r.roundRect(x, y + 58, w, 6, 3, 0xFF2A2F47);
        r.roundRect(x, y + 58, Math.max(6f, w * eased), 6, 3, GOLD);
    }

    private void clipAndAlpha(Render2D r, float x, float y, float w, float h, float t) {
        float bw = w / 2f - 4;
        r.pushClip(x, y, bw, h);
        r.rotatedRoundRect(x - 10, y + h / 2f - 30, bw + 20, 60, 14, t * 0.7f, PINK);
        r.popClip();
        float cx = x + bw + 8;
        int sq = 6;
        for (int i = 0; i < bw / sq; i++) for (int j = 0; j < h / sq; j++)
            if ((i + j) % 2 == 0) r.rect(cx + i * sq, y + j * sq, sq, sq, 0xFF3A3F58);
        for (int i = 0; i < 4; i++) r.roundRect(cx + i * (bw / 4f), y + h / 4f, bw / 4f + 2, h / 2f, 6, Color.withAlpha(BLUE, 60 + i * 55));
    }

    private void stats(Render2D r, float x, float y, float w, float h) {
        RenderCore c = r.core();
        TextRenderer t = c.text();
        String[] lines = {
            String.format("FPS %d   CPU build %.2f ms", MinecraftClient.getInstance().getCurrentFps(), cpuMsAvg),
            "Quality " + c.settings().quality() + (c.settings().blur() ? "" : ", blur off"),
            "Resources alive " + c.resources().liveCount() + ", atlases " + t.atlasCount(),
            "Animations " + c.animation().size() + ", GUI scale " + (int) MinecraftClient.getInstance().getWindow().getScaleFactor(),
            "Fallback font: " + c.text().family(TextRenderer.DEFAULT_FAMILY).usesFallback()};
        float cy = y;
        for (String s : lines) {
            t.draw(r, s, x, cy, 8f, DIM);
            cy += t.lineHeight(8f, FontStyle.REGULAR) + 1;
        }
    }
}
