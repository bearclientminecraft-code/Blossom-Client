package dev.blossom.visuals.hand;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.screen.RawInput;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.RenderCore;
import dev.blossom.render.mc.text.FontStyle;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import dev.blossom.visuals.module.CustomHandModule;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Arm;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Custom Hand editor inside the chat screen: press the left mouse button on the left or right half of the screen and
 * drag to move that hand (Shift + drag: depth). Mouse state is polled from GLFW after each chat frame, so it needs no
 * input callbacks whose signatures changed in 1.21.9+. Values snap to the 0.01 grid of the settings; the hand itself
 * follows with a spring, tilts with the drag speed and lifts while held. A hint and two handles are drawn on top.
 */
public final class HandEditor {
    private static final long REOPEN_GAP_NANOS = 150_000_000L;
    private static final float SENSITIVITY = 2.2f;   // full screen width = 2.2 units

    private static boolean wasDown, dragging;
    private static Arm arm = Arm.RIGHT;
    private static int lastX, lastY;
    private static float velocity;
    private static long grabNanos, releaseNanos, openNanos, lastFrameNanos;

    private HandEditor() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) ScreenEvents.afterRender(screen).register(HandEditor::afterRender);
        });
    }

    private static void afterRender(Screen screen, DrawContext context, int mouseX, int mouseY, float tickDelta) {
        CustomHandModule hand = Visuals.hand();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean down = RawInput.leftMouseDown();
        long now = System.nanoTime();
        if (now - lastFrameNanos > REOPEN_GAP_NANOS) {
            openNanos = now;
            wasDown = down;   // a click that opened nothing here must not start a drag
        }
        lastFrameNanos = now;
        if (!hand.module.enabled() || !hand.editInChat.value() || mc.player == null) {
            if (dragging) release(hand, now);
            wasDown = down;
            return;
        }
        HookStatus.hit("hand_editor");
        int w = screen.width, h = screen.height;

        if (down && !wasDown && mouseY < h - 16 && !dev.blossom.visuals.hud.HudManager.capturesMouse(mouseX, mouseY)) {
            dragging = true;
            arm = mouseX >= w / 2 ? Arm.RIGHT : Arm.LEFT;
            lastX = mouseX;
            lastY = mouseY;
            velocity = 0f;
            grabNanos = now;
        }
        if (dragging && down) {
            int dx = mouseX - lastX, dy = mouseY - lastY;
            lastX = mouseX;
            lastY = mouseY;
            float k = SENSITIVITY / Math.max(1, w);
            NumberSetting[] s = hand.settingsFor(arm);
            boolean depth = RawInput.keyDown(GLFW.GLFW_KEY_LEFT_SHIFT) || RawInput.keyDown(GLFW.GLFW_KEY_RIGHT_SHIFT);
            if (depth) {
                s[2].set(s[2].value() + dy * k);
            } else {
                s[0].set(s[0].value() + (arm == Arm.RIGHT ? dx : -dx) * k);
                s[1].set(s[1].value() - dy * k);
            }
            velocity = velocity * 0.75f + dx * 0.25f;
            float tilt = -velocity * 3f;
            if (hand.together()) {
                hand.setDrag(Arm.RIGHT, true, tilt);
                hand.setDrag(Arm.LEFT, true, -tilt);
            } else {
                hand.setDrag(arm, true, arm == Arm.RIGHT ? tilt : -tilt);
            }
        } else if (dragging) {
            release(hand, now);
        }
        wasDown = down;

        drawOverlay(context, hand, w, h, mouseX, mouseY, now);
    }

    private static void release(CustomHandModule hand, long now) {
        dragging = false;
        releaseNanos = now;
        hand.setDrag(Arm.RIGHT, false, 0f);
        hand.setDrag(Arm.LEFT, false, 0f);
        if (BlossomClientGui.initialized()) BlossomClientGui.context().modulesChanged();
    }

    // ---- overlay ----

    private static void drawOverlay(DrawContext context, CustomHandModule hand, int w, int h, int mouseX, int mouseY, long now) {
        if (!BlossomClientGui.initialized()) return;
        Theme t = BlossomClientGui.context().themes().resolve();
        int accent = t.accent();
        RenderCore core = RenderCore.get();
        Render2D r = core.render2d();
        r.begin(context);
        try {
            float open = Easing.CUBIC_OUT.apply(Math.min(1f, (now - openNanos) / 1e6f / 280f));

            String hint = BlossomClientGui.context().loc().tr("visuals.hand.hint");
            float size = 8f;
            float tw = core.text().width(hint, size, FontStyle.REGULAR);
            float pw = tw + 20f, ph = 18f, px = (w - pw) / 2f, py = 6f - (1f - open) * 12f;
            r.shadow(px, py, pw, ph, CornerRadii.of(9), 10, 0, 3, Color.withAlpha(0, Math.round(open * 90)));
            r.roundRect(px, py, pw, ph, 9f, Color.withAlpha(0x14141C, Math.round(open * 215)));
            r.border(px, py, pw, ph, CornerRadii.of(9), 1f, Color.withAlpha(accent, Math.round(open * 120)));
            core.text().drawCentered(r, hint, w / 2f, py + 5f, size, Color.withAlpha(0xFFFFFF, Math.round(open * 255)),
                FontStyle.REGULAR, false);

            handle(r, core, hand, Arm.RIGHT, w, h, mouseX, mouseY, now, open, accent);
            handle(r, core, hand, Arm.LEFT, w, h, mouseX, mouseY, now, hand.together() ? open * 0.6f : open, accent);
        } finally {
            r.end();
        }
    }

    /** A glowing handle roughly where the hand is on screen; it pops when grabbed and shows the values. */
    private static void handle(Render2D r, RenderCore core, CustomHandModule hand, Arm which, int w, int h,
                               int mouseX, int mouseY, long now, float open, int accent) {
        NumberSetting[] s = hand.settingsFor(which);
        float side = which == Arm.RIGHT ? 1f : -1f;
        float cx = w / 2f + side * (w * 0.28f + (float) s[0].value() * w * 0.2f);
        float cy = h * 0.78f - (float) s[1].value() * h * 0.3f;
        boolean active = dragging && (arm == which || hand.together());
        boolean hover = !dragging && (which == Arm.RIGHT ? mouseX >= w / 2 : mouseX < w / 2) && mouseY < h - 16;

        float grab;
        if (active) grab = Easing.BACK_OUT.apply(Math.min(1f, (now - grabNanos) / 1e6f / 260f));
        else if (releaseNanos == 0L) grab = 0f;
        else grab = 1f - Easing.CUBIC_OUT.apply(Math.min(1f, (now - releaseNanos) / 1e6f / 220f));
        grab = Math.max(0f, grab);

        float radius = (9f + 5f * grab + (hover ? 1.5f : 0f)) * (0.6f + 0.4f * open);
        int glowA = Math.min(255, Math.round(open * (40 + 80 * grab)));
        r.circle(cx, cy, radius + 7f, Color.withAlpha(accent, glowA / 3));
        r.circle(cx, cy, radius, Color.withAlpha(accent, glowA));
        r.ring(cx, cy, radius, 1.5f, Color.withAlpha(0xFFFFFF, Math.min(255, Math.round(open * (150 + 100 * grab)))));
        r.circle(cx, cy, 2.5f, Color.withAlpha(0xFFFFFF, Math.round(open * 230)));

        if (active || hover) {
            String label = String.format(Locale.ROOT, "X %.2f  Y %.2f  Z %.2f  x%.2f",
                s[0].value(), s[1].value(), s[2].value(), s[3].value());
            float size = 7f;
            float lw = core.text().width(label, size, FontStyle.REGULAR) + 12f;
            float lx = Math.max(4f, Math.min(w - lw - 4f, cx - lw / 2f)), ly = cy + radius + 6f;
            r.roundRect(lx, ly, lw, 14f, 7f, Color.withAlpha(0x14141C, Math.round(open * 200)));
            core.text().drawCentered(r, label, lx + lw / 2f, ly + 3.5f, size, Color.withAlpha(0xFFFFFF, Math.round(open * 240)),
                FontStyle.REGULAR, false);
        }
    }
}
