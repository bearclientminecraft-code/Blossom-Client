package dev.blossom.visuals.hud;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import dev.blossom.visuals.hud.core.HudMath;
import dev.blossom.visuals.hud.element.HotkeysElement;
import dev.blossom.visuals.hud.element.HudElement;
import dev.blossom.visuals.hud.element.NotificationsElement;
import dev.blossom.visuals.hud.element.PotionListElement;
import dev.blossom.visuals.hud.element.TargetHudElement;
import dev.blossom.visuals.hud.element.WatermarkElement;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.world.ClientWorld;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Owns the HUD elements: per-frame update and drawing (HudRenderCallback), the boss bar avoidance, and the editor that is
 * active while the chat is open (drag with LMB, size and on/off buttons).
 *
 * UNVERIFIED against 1.21.11: HudRenderCallback (may be deprecated in favour of HudElementRegistry in newer Fabric API),
 * ScreenEvents.afterRender signature, Window.getHandle().
 */
public final class HudManager {
    private static final List<HudElement> ELEMENTS = List.of(
        new WatermarkElement(), new HotkeysElement(), new NotificationsElement(), new TargetHudElement(), new PotionListElement());
    private static final HudPainter PAINTER = new HudPainter();
    private static final float[][] RECTS = new float[ELEMENTS.size()][]; // x, y, w, h of the last frame, null = hidden

    private static long lastNs;
    private static ClientWorld lastWorld;
    private static boolean registered;

    // editor state
    private static boolean prevDown;
    private static int dragging = -1;
    private static float grabX, grabY;
    private record Btn(float x, float y, float w, float h, Runnable act) {
        boolean hit(float mx, float my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private static final float PANEL_W = 168f, PANEL_ROW_H = 16f, PANEL_Y = 6f;

    private HudManager() {}

    /**
     * True when a press at (mx, my) belongs to the HUD editor (an element, the settings panel, or a drag in progress).
     * The Custom Hand editor must not start its own drag then, otherwise both move at once.
     */
    public static boolean capturesMouse(float mx, float my) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!editing(mc)) return false;
        if (dragging >= 0) return true;
        float sw = mc.getWindow().getScaledWidth();
        float ph = 20f + ELEMENTS.size() * PANEL_ROW_H + 20f, px = sw - PANEL_W - 6f;
        if (mx >= px && mx < px + PANEL_W && my >= PANEL_Y && my < PANEL_Y + ph) return true;
        for (float[] r : RECTS) {
            if (r != null && mx >= r[0] - 2f && mx < r[0] + r[2] + 2f && my >= r[1] - 2f && my < r[1] + r[3] + 2f) return true;
        }
        return false;
    }

    public static synchronized void register() {
        if (registered) return;
        registered = true;
        HudConfig.load(ELEMENTS);
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> render(ctx));
        ClientTickEvents.END_CLIENT_TICK.register(HudManager::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof ChatScreen) {
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> editorRender(ctx, mx, my));
            }
        });
    }

    private static boolean editing(MinecraftClient mc) {
        return Visuals.hud().active() && mc.currentScreen instanceof ChatScreen;
    }

    private static void tick(MinecraftClient mc) {
        if (mc.world != lastWorld) { lastWorld = mc.world; HudState.resetWorldData(); }
        if (mc.player != null && mc.world != null) {
            HudState.SPEED.onTick(mc.player.getX(), mc.player.getZ());
            HudModuleToggles.tick(); // tracks every tick, announces only while the HUD is on
            if (Visuals.hud().active()) HudSources.tick(mc);
        }
        HudConfig.flushIfDue(ELEMENTS, dragging >= 0);
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Visuals.hud().active() || mc.player == null || mc.world == null || mc.options.hudHidden) {
            for (int i = 0; i < RECTS.length; i++) RECTS[i] = null;
            return;
        }
        HookStatus.hit("hud");
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : (now - lastNs) / 1e9f;
        lastNs = now;
        float sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        boolean editing = editing(mc);
        HudTheme.Colors colors = HudTheme.resolve();
        HudFrame f = new HudFrame(mc, mc.player, sw, sh, dt, colors, editing, now);
        float bossBottom = HudMath.bossBarsBottom(HudBossBars.count(mc), (int) sh);

        for (int i = 0; i < ELEMENTS.size(); i++) {
            HudElement e = ELEMENTS.get(i);
            if (!e.enabled && e.presence.get() < 0.01f) { RECTS[i] = null; continue; }
            e.update(f);
            boolean want = e.enabled && (editing || e.wantsDraw(f));
            float pres = e.presence.update(want ? 1f : 0f, dt, 12f);
            if (pres < 0.01f) { RECTS[i] = null; continue; }
            float w = e.w * e.scale, h = e.h * e.scale;
            double[] def = e.defaults(w, h, sw, sh);
            float[] pos = HudMath.position(e.fx != null ? e.fx : def[0], e.fy != null ? e.fy : def[1], w, h, sw, sh);
            float shift = 0f;
            if (e.avoidsBossBar()) {
                float need = HudMath.overlapsBossX(pos[0], w, sw) ? HudMath.shiftBelowBoss(pos[1], bossBottom, 4f) : 0f;
                shift = e.extraY.update(need, dt, 10f);
            }
            e.centerX = pos[0] + w / 2f;
            RECTS[i] = new float[] { pos[0], pos[1] + shift, w, h, pres };
        }

        PAINTER.begin(ctx);
        for (int i = 0; i < ELEMENTS.size(); i++) {
            float[] r = RECTS[i];
            if (r == null) continue;
            HudElement e = ELEMENTS.get(i);
            PAINTER.at(r[0], r[1], e.scale, r[4], colors);
            e.draw(PAINTER, f);
        }
        PAINTER.end();
    }

    // ---------------------------------------------------------------- editor

    private static void editorRender(DrawContext ctx, int mx, int my) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!editing(mc)) { dragging = -1; return; }
        HookStatus.hit("hud_editor");
        float sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        HudTheme.Colors c = HudTheme.resolve();
        boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean pressed = down && !prevDown, released = !down && prevDown;
        prevDown = down;

        // settings panel, top right
        float pw = PANEL_W, rowH = PANEL_ROW_H, px = sw - pw - 6f, py = PANEL_Y;
        float ph = 20f + ELEMENTS.size() * rowH + 20f;
        List<Btn> btns = new ArrayList<>();
        boolean ru = HudText.ru();
        for (int i = 0; i < ELEMENTS.size(); i++) {
            HudElement e = ELEMENTS.get(i);
            float y = py + 20f + i * rowH;
            btns.add(new Btn(px + pw - 78f, y + 2f, 26f, 12f, () -> { e.enabled = !e.enabled; HudConfig.markDirty(); }));
            btns.add(new Btn(px + pw - 48f, y + 2f, 12f, 12f, () -> { setScale(e, e.scale - 0.1f); }));
            btns.add(new Btn(px + pw - 20f, y + 2f, 12f, 12f, () -> { setScale(e, e.scale + 0.1f); }));
        }
        btns.add(new Btn(px + 8f, py + ph - 18f, pw - 16f, 14f, () -> {
            for (HudElement e : ELEMENTS) { e.fx = null; e.fy = null; e.scale = 1f; e.enabled = true; }
            HudConfig.markDirty();
        }));

        boolean onPanel = mx >= px && mx < px + pw && my >= py && my < py + ph;
        if (pressed) {
            Btn hit = null;
            for (Btn b : btns) if (b.hit(mx, my)) { hit = b; break; }
            if (hit != null) hit.act().run();
            else if (!onPanel) {
                dragging = -1;
                for (int i = ELEMENTS.size() - 1; i >= 0; i--) {
                    float[] r = RECTS[i];
                    if (r != null && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                        dragging = i; grabX = mx - r[0]; grabY = my - r[1];
                        break;
                    }
                }
            }
        }
        if (dragging >= 0 && down) {
            HudElement e = ELEMENTS.get(dragging);
            float[] r = RECTS[dragging];
            if (r != null) {
                float nx = HudMath.snapX(mx - grabX, r[2], sw);
                float ny = my - grabY - e.extraY.get(); // the boss bar shift is not part of the saved position
                nx = HudMath.clamp(nx, 2f, sw - r[2] - 2f);
                ny = HudMath.clamp(ny, 2f, sh - r[3] - 2f);
                double[] fr = HudMath.toFractions(nx, ny, r[2], sw, sh);
                e.fx = fr[0]; e.fy = fr[1];
                HudConfig.markDirty();
            }
        }
        if (released || !down) dragging = -1;

        PAINTER.begin(ctx);
        PAINTER.at(0f, 0f, 1f, 1f, c);
        for (int i = 0; i < ELEMENTS.size(); i++) {
            float[] r = RECTS[i];
            if (r == null) continue;
            boolean hot = i == dragging || (dragging < 0 && !onPanel && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]);
            PAINTER.outline(r[0] - 2f, r[1] - 2f, r[2] + 4f, r[3] + 4f, hot ? c.accent() : dev.blossom.visuals.hud.core.HudColors.mulAlpha(c.accent(), 0.45f));
        }
        PAINTER.panel(px, py, pw, ph, 8f);
        PAINTER.text(ru ? "HUD: тяни элементы мышью" : "HUD: drag elements", px + 8f, py + 6f, 8f, c.text());
        for (int i = 0; i < ELEMENTS.size(); i++) {
            HudElement e = ELEMENTS.get(i);
            float y = py + 20f + i * rowH;
            PAINTER.text(e.name(ru), px + 8f, y + 4f, 8f, e.enabled ? c.text() : c.sub());
            PAINTER.fill(px + pw - 78f, y + 2f, 26f, 12f, 6f, e.enabled ? c.accent() : c.track());
            PAINTER.text(e.enabled ? (ru ? "вкл" : "on") : (ru ? "выкл" : "off"), px + pw - 74f, y + 4f, 7f, c.text());
            PAINTER.fill(px + pw - 48f, y + 2f, 12f, 12f, 4f, c.track());
            PAINTER.text("-", px + pw - 44.5f, y + 3.5f, 8f, c.text());
            PAINTER.text(String.format(java.util.Locale.ROOT, "%.1f", e.scale), px + pw - 35f, y + 4f, 7f, c.sub());
            PAINTER.fill(px + pw - 20f, y + 2f, 12f, 12f, 4f, c.track());
            PAINTER.text("+", px + pw - 16.5f, y + 3.5f, 8f, c.text());
        }
        PAINTER.fill(px + 8f, py + ph - 18f, pw - 16f, 14f, 6f, c.track());
        PAINTER.text(ru ? "Сбросить всё" : "Reset all", px + pw / 2f - HudText.width(ru ? "Сбросить всё" : "Reset all", 8f) / 2f, py + ph - 15f, 8f, c.text());
        PAINTER.end();
    }

    private static void setScale(HudElement e, float v) {
        e.scale = HudMath.clamp(Math.round(v * 10f) / 10f, 0.6f, 1.6f);
        HudConfig.markDirty();
    }
}
