package dev.blossom.visuals.hud;

import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.visuals.hud.core.HudColors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The only class that draws. Shapes and text go through the project's Render2D (calls copied from the README example);
 * item, texture and skin drawing use vanilla DrawContext and are queued, then run after Render2D.end(), so they always
 * land on top of panels. Elements draw in local units: origin (0,0) is the element's top-left and everything is
 * multiplied by the element scale and the current alpha here.
 *
 * UNVERIFIED against 1.21.11 and the project: the render package imports (CornerRadii location, float parameter types of
 * Render2D), DrawContext.drawTexture (13 argument form), drawGuiTexture, getMatrices() as a Matrix3x2fStack, PlayerSkinDrawer.draw.
 */
public final class HudPainter {
    private static final String NS = "blossom_render";

    private DrawContext ctx;
    private Render2D r;
    private RenderCore core;
    private float ox, oy, s = 1f, baseA = 1f, a = 1f;
    private HudTheme.Colors c;
    private final List<Runnable> sprites = new ArrayList<>();

    public void begin(DrawContext context) {
        ctx = context;
        core = RenderCore.get();
        r = core.render2d();
        sprites.clear();
        r.begin(context);
    }

    public void end() {
        r.end();
        for (Runnable q : sprites) q.run();
        sprites.clear();
    }

    /** Sets the local origin (absolute GUI pixels), element scale, element opacity and colors. */
    public void at(float x, float y, float scale, float alpha, HudTheme.Colors colors) {
        ox = x; oy = y; s = scale; baseA = alpha; a = alpha; c = colors;
    }

    /** Multiplies the opacity of the following calls (relative to the element opacity). */
    public void alpha(float m) { a = baseA * Math.max(0f, Math.min(1f, m)); }

    public HudTheme.Colors colors() { return c; }

    private float X(float x) { return ox + x * s; }
    private float Y(float y) { return oy + y * s; }
    private int col(int argb) { return HudColors.mulAlpha(argb, a); }

    public void panel(float x, float y, float w, float h, float radius) {
        if (a < 0.01f) return;
        r.shadow(X(x), Y(y), w * s, h * s, CornerRadii.of(radius * s), 12, 0, 4, col(0x55000000));
        if (c.glass()) r.glass(X(x), Y(y), w * s, h * s, CornerRadii.of(radius * s), col(c.panel()));
        else r.roundRect(X(x), Y(y), w * s, h * s, CornerRadii.of(radius * s), col(c.panel()));
    }

    public void fill(float x, float y, float w, float h, float radius, int argb) {
        if (a < 0.01f || w <= 0f || h <= 0f) return;
        r.roundRect(X(x), Y(y), w * s, h * s, CornerRadii.of(Math.min(radius, Math.min(w, h) / 2f) * s), col(argb));
    }

    /** Text with its top at y. */
    public void text(String str, float x, float y, float size, int argb) {
        if (a < 0.01f || str == null || str.isEmpty()) return;
        core.text().draw(r, str, X(x), Y(y), size * s, col(argb));
    }

    public void textRight(String str, float right, float y, float size, int argb) {
        text(str, right - HudText.width(str, size), y, size, argb);
    }

    /** Side of the square icon textures in assets/.../hud (128, cut from the reference sheet). */
    private static final int ICON_TEX = 128;

    public void icon(String name, float x, float y, float size, int argb) {
        if (a < 0.01f) return;
        Identifier id = Identifier.of(NS, "textures/gui/hud/" + name + ".png");
        int px = Math.round(X(x)), py = Math.round(Y(y)), sz = Math.max(1, Math.round(size * s)), color = col(argb);
        sprites.add(() -> ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, px, py, 0f, 0f, sz, sz, ICON_TEX, ICON_TEX, ICON_TEX, ICON_TEX, color));
    }

    /**
     * Vector HUD icons drawn from Render2D primitives (crisp at any scale, tinted by {@code argb}).
     * Names: user, logo, fps, ping, tps, bps, keys, module.
     */
    public void vicon(String name, float x, float y, float size, int argb) {
        if (a < 0.01f) return;
        float S = size * s, rr = S / 2f, cx = X(x) + rr, cy = Y(y) + rr;
        float th = Math.max(0.9f, S * 0.12f);
        int col = col(argb);
        switch (name) {
            case "user" -> {
                r.circle(cx, cy - rr * 0.34f, rr * 0.34f, col);
                r.arc(cx, cy + rr * 0.92f, rr * 0.74f, th * 1.15f, 180f, 180f, col);
            }
            case "logo" -> {               // five-petal blossom
                for (int i = 0; i < 5; i++) {
                    double ang = Math.toRadians(-90.0 + i * 72.0);
                    r.circle(cx + (float) Math.cos(ang) * rr * 0.46f, cy + (float) Math.sin(ang) * rr * 0.46f, rr * 0.34f, col);
                }
                r.circle(cx, cy, rr * 0.16f, HudColors.mulAlpha(c.panel() | 0xFF000000, a));
            }
            case "fps" -> {                // disc with a ring
                r.ring(cx, cy, rr * 0.84f, th, col);
                r.circle(cx, cy, rr * 0.44f, col);
            }
            case "ping" -> {               // cloud
                r.circle(cx - rr * 0.40f, cy + rr * 0.12f, rr * 0.34f, col);
                r.circle(cx + rr * 0.02f, cy - rr * 0.14f, rr * 0.46f, col);
                r.circle(cx + rr * 0.46f, cy + rr * 0.16f, rr * 0.30f, col);
                r.roundRect(cx - rr * 0.70f, cy + rr * 0.12f, rr * 1.46f, rr * 0.36f, rr * 0.18f, col);
            }
            case "tps" -> {                // four rising bars
                float bw = rr * 0.30f, gap = rr * 0.14f, x0 = cx - (4 * bw + 3 * gap) / 2f, base = cy + rr * 0.82f;
                for (int i = 0; i < 4; i++) {
                    float bh = rr * (0.50f + 0.40f * i);
                    r.roundRect(x0 + i * (bw + gap), base - bh, bw, bh, bw * 0.4f, col);
                }
            }
            case "bps" -> {                // speedometer: open arc, needle, hub
                r.arc(cx, cy + rr * 0.08f, rr * 0.80f, th, 150f, 240f, col);
                r.line(cx, cy + rr * 0.08f, cx + rr * 0.46f, cy - rr * 0.36f, th, col);
                r.circle(cx, cy + rr * 0.08f, rr * 0.15f, col);
            }
            case "keys" -> {               // keyboard: frame, three keys, space bar
                r.border(cx - rr * 0.92f, cy - rr * 0.64f, rr * 1.84f, rr * 1.28f, CornerRadii.of(rr * 0.28f), th, col);
                for (int i = -1; i <= 1; i++) r.circle(cx + i * rr * 0.42f, cy - rr * 0.18f, rr * 0.12f, col);
                r.roundRect(cx - rr * 0.44f, cy + rr * 0.18f, rr * 0.88f, rr * 0.18f, rr * 0.09f, col);
            }
            case "module" -> {             // 2x2 tiles
                float t = rr * 0.72f, g = rr * 0.18f;
                for (int i = 0; i < 4; i++)
                    r.roundRect(cx + ((i & 1) == 0 ? -t - g / 2f : g / 2f), cy + (i < 2 ? -t - g / 2f : g / 2f), t, t, t * 0.3f, col);
            }
            default -> { }
        }
    }

    /** Vanilla GUI sprite, e.g. minecraft:mob_effect/speed. */
    public void guiSprite(Identifier id, float x, float y, float size) {
        if (a < 0.01f) return;
        int px = Math.round(X(x)), py = Math.round(Y(y)), sz = Math.max(1, Math.round(size * s));
        int tint = col(0xFFFFFFFF);
        sprites.add(() -> ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, id, px, py, sz, sz, tint));
    }

    /** Items cannot be tinted, so they shrink toward their center as the element fades and vanish with it. */
    public void item(ItemStack stack, float x, float y, float size) {
        if (a < 0.05f || stack == null || stack.isEmpty()) return;
        float shown = size * a, inset = (size - shown) / 2f;
        float px = X(x + inset), py = Y(y + inset), k = shown * s / 16f;
        sprites.add(() -> {
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(px, py);
            m.scale(k, k);
            ctx.drawItem(stack, 0, 0);
            m.popMatrix();
        });
    }

    /** Player skin face, or a letter tile for other entities. */
    public void face(LivingEntity e, float x, float y, float size) {
        if (a < 0.01f) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(e.getUuid());
        if (entry == null) {
            fill(x, y, size, size, 4f, HudColors.mix(c.panel() | 0xFF000000, c.accent(), 0.35f));
            String letter = e.getName().getString();
            letter = letter.isEmpty() ? "?" : letter.substring(0, 1).toUpperCase();
            text(letter, x + size / 2f - HudText.width(letter, size * 0.5f) / 2f, y + size * 0.25f, size * 0.5f, c.text());
            return;
        }
        int px = Math.round(X(x)), py = Math.round(Y(y)), sz = Math.max(1, Math.round(size * s));
        var skin = entry.getSkinTextures();
        int tint = col(0xFFFFFFFF); // the head fades together with the panel
        sprites.add(() -> PlayerSkinDrawer.draw(ctx, skin, px, py, sz, tint));
    }

    /** 1 px rounded outline built from four thin rectangles. Absolute coordinates (call at(0,0,1,...) first). */
    public void outline(float x, float y, float w, float h, int argb) {
        fill(x, y, w, 1f, 0f, argb);
        fill(x, y + h - 1f, w, 1f, 0f, argb);
        fill(x, y + 1f, 1f, h - 2f, 0f, argb);
        fill(x + w - 1f, y + 1f, 1f, h - 2f, 0f, argb);
    }
}
