package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.input.KeyNames;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;
import org.lwjgl.glfw.GLFW;

/**
 * The bind window of a {@link KeySetting}: a 4:3 panel centered on the area it is given (the content pane of the
 * menu, to the right of the sidebar and below the header) that opens outwards from its horizontal center line. Click the big key
 * to start the capture, then press any keyboard key to bind it; Esc cancels the capture (a second Esc closes the
 * window), "Unbind" clears the bind, a click outside closes the window.
 *
 * <p>While the capture waits, every key press and typed character is swallowed ({@link #capturesKeys()}), so the
 * menu key does not close the menu and the search field does not receive the letter. After a bind the window shows
 * the new key for {@link #AUTO_CLOSE_MS} and closes itself. Client thread only; owned by one page.
 */
public final class KeyBindPopup {
    /** Design size, 4:3. Inner layout scales with the real width, so a narrow page shrinks it proportionally. */
    public static final float DESIGN_W = 64f, DESIGN_H = 48f;
    static final long AUTO_CLOSE_MS = 450L;
    private static final long EAT_CHAR_MS = 100L;
    private static final float OPEN_MS = 240f, CLOSE_MS = 140f, SHADOW_REACH = 24f;

    private final Runnable onChange;
    private KeySetting setting;
    private Object animKey = new Object();
    private boolean open, waiting;
    private Rect box = Rect.EMPTY, cap = Rect.EMPTY, clear = Rect.EMPTY;
    private float openK;
    private long closeAtMillis, eatCharUntilMillis;

    /** @param onChange called after the bind changed (the page reports it to the GuiContext so it is saved) */
    public KeyBindPopup(Runnable onChange) { this.onChange = onChange; }

    /** True from {@link #open} until {@link #close}; false while the closing animation still plays. */
    public boolean isOpen() { return open && setting != null; }
    public KeySetting setting() { return setting; }
    public boolean waiting() { return open && waiting; }
    public Rect box() { return box; }

    public void open(KeySetting s) {
        this.setting = s;
        this.animKey = new Object();   // restarts the slide-out
        this.open = true;
        this.waiting = false;
        this.closeAtMillis = 0L;
    }

    /** Starts the slide-in of the closing animation; the state is dropped when it has finished (see render). */
    public void close() {
        open = false;
        waiting = false;
        closeAtMillis = 0L;
    }

    // ---------------------------------------------------------------- render
    /** @param area the content pane of the menu: the bind window is centered in it and never leaves it */
    public void render(UiFrame f, Rect area, float u) {
        if (setting == null) return;
        long now = System.currentTimeMillis();
        if (open && closeAtMillis != 0L && now >= closeAtMillis) close();
        float k = f.animFrom(animKey, "open", 0f, open ? 1f : 0f, open ? OPEN_MS : CLOSE_MS, open ? Easing.CUBIC_OUT : Easing.CUBIC_IN_OUT);
        openK = k;
        if (!open && k < 0.01f) {
            setting = null;
            box = cap = clear = Rect.EMPTY;
            return;
        }

        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float w = Math.min(DESIGN_W * u, Math.min(area.w() - 4f * u, (area.h() - 4f * u) * 4f / 3f));
        if (w <= 8f * u) return;   // no room at all: nothing to draw, nothing to click
        float h = w * 0.75f, s = w / DESIGN_W;

        float x = area.centerX() - w / 2f, y = area.centerY() - h / 2f;
        box = new Rect(x, y, w, h);

        // Grows from the center line: the visible band widens up and down; the shadow is revealed with it.
        float reach = SHADOW_REACH * u * k, rev = h * k;
        Rect clip = new Rect(x - SHADOW_REACH * u, area.centerY() - rev / 2f - reach, w + 2f * SHADOW_REACH * u, rev + 2f * reach);
        c.pushClip(clip);
        c.pushAlpha(k);
        Panels.window(c, t, box, Panels.radius(t, 3.4f, u), u);

        String title = c.fit(f.trOr(setting.nameKey()), 5.4f * s, FontStyle.BOLD, w - 10f * s);
        c.textMid(title, box.x() + 5f * s, box.y() + 7f * s, 5.4f * s, t.textPrimary(), FontStyle.BOLD);

        cap = new Rect(box.x() + (w - 40f * s) / 2f, box.y() + 11.5f * s, 40f * s, 14f * s);
        boolean interactive = open && k > 0.6f;
        float hover = f.anim(this, "cap.hover", interactive && f.hovered(cap), 140f, Easing.CUBIC_OUT);
        float pulse = waiting ? 0.65f + 0.35f * (float) Math.sin(now / 180.0 * t.animationSpeed()) : hover;
        int text = Panels.button(c, t, cap, Panels.controlRadius(t, cap.h(), u), pulse, Panels.ButtonStyle.SECONDARY);
        String label = waiting ? f.tr("bind.press") : setting.bound() ? KeyNames.name(setting.key()) : f.tr("bind.none");
        float size = (waiting ? 5.6f : 7.2f) * s;
        c.textCentered(c.fit(label, size, FontStyle.BOLD, cap.w() - 6f * s), cap, size, waiting ? t.accentText() : text, FontStyle.BOLD);

        String[] hint = wrap(c, f.tr(waiting ? "bind.hint.waiting" : "bind.hint"), 4.2f * s, w - 8f * s);
        for (int i = 0; i < hint.length; i++) {
            c.textMid(hint[i], box.centerX() - c.width(hint[i], 4.2f * s, FontStyle.REGULAR) / 2f, box.y() + (30f + 5f * i) * s, 4.2f * s, t.textMuted(), FontStyle.REGULAR);
        }

        if (setting.bound()) {
            clear = new Rect(box.x() + (w - 24f * s) / 2f, box.y() + 39.5f * s, 24f * s, 6f * s);
            float ch = f.anim(this, "clear.hover", interactive && f.hovered(clear), 120f, Easing.CUBIC_OUT);
            int ct = Panels.button(c, t, clear, Panels.controlRadius(t, clear.h(), u), ch, Panels.ButtonStyle.DANGER);
            c.textCentered(c.fit(f.tr("bind.clear"), 4.4f * s, FontStyle.REGULAR, clear.w() - 3f * s), clear, 4.4f * s, ct, FontStyle.REGULAR);
        } else {
            clear = Rect.EMPTY;
        }
        c.popAlpha();
        c.popClip();
    }

    /** One line if it fits, otherwise two lines split at the space that balances them; each line is cut with an ellipsis if still too wide. */
    private static String[] wrap(UiCanvas c, String text, float size, float maxW) {
        if (c.width(text, size, FontStyle.REGULAR) <= maxW) return new String[] {text};
        String[] words = text.split(" ");
        int bestAt = -1;
        float bestW = Float.MAX_VALUE;
        for (int i = 1; i < words.length; i++) {
            float a = c.width(String.join(" ", java.util.Arrays.copyOfRange(words, 0, i)), size, FontStyle.REGULAR);
            float b = c.width(String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length)), size, FontStyle.REGULAR);
            if (Math.max(a, b) < bestW) { bestW = Math.max(a, b); bestAt = i; }
        }
        if (bestAt < 0) return new String[] {c.fit(text, size, FontStyle.REGULAR, maxW)};
        return new String[] {
            c.fit(String.join(" ", java.util.Arrays.copyOfRange(words, 0, bestAt)), size, FontStyle.REGULAR, maxW),
            c.fit(String.join(" ", java.util.Arrays.copyOfRange(words, bestAt, words.length)), size, FontStyle.REGULAR, maxW)};
    }

    // ---------------------------------------------------------------- input
    public boolean mouseClicked(double x, double y, int button) {
        if (setting == null || !open) return false;
        if (box.contains(x, y)) {
            if (button == 0 && openK >= 0.6f) {
                if (cap.contains(x, y)) {
                    waiting = !waiting;
                    closeAtMillis = 0L;
                } else if (setting.bound() && clear.contains(x, y)) {
                    setting.clear();
                    onChange.run();
                    close();
                }
            }
            return true;   // a click on the window never reaches the rows below it
        }
        close();
        return button == 0;   // click-away only closes; a right click elsewhere may open something else
    }

    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (setting == null || !open) return false;
        if (waiting) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                waiting = false;
            } else if (KeySetting.isBindable(key)) {
                setting.set(key);
                onChange.run();
                waiting = false;
                long now = System.currentTimeMillis();
                closeAtMillis = now + AUTO_CLOSE_MS;
                eatCharUntilMillis = now + EAT_CHAR_MS;   // the character event of this very key follows in the same poll
            }
            return true;   // everything is swallowed while waiting (a key that cannot be bound is ignored)
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }

    public boolean charTyped(int codePoint) {
        if (waiting()) return true;
        return System.currentTimeMillis() < eatCharUntilMillis;
    }
}
