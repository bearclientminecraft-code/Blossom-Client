package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import dev.blossom.render.mc.text.FontStyle;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntPredicate;

/**
 * Single-line text field: placeholder, caret, optional leading icon and clear button, Ctrl+V paste.
 * Esc clears the text first, then removes focus. One code point is one character (surrogates are never split).
 */
public class TextInput extends UiComponent {
    private static final float TEXT_SIZE = 5.6f;

    private final StringBuilder text = new StringBuilder();
    private final String placeholderKey;
    private final int maxChars;
    private final IntPredicate filter;
    private final String leadingIcon;
    private final boolean clearable;
    private boolean focused;
    private Runnable onEnter = () -> {};
    private Runnable onChange = () -> {};

    public TextInput(String placeholderKey, int maxChars, IntPredicate filter, String leadingIcon, boolean clearable) {
        this.placeholderKey = placeholderKey;
        this.maxChars = maxChars;
        this.filter = filter;
        this.leadingIcon = leadingIcon;
        this.clearable = clearable;
    }

    public final String text() { return text.toString(); }
    public final boolean focused() { return focused; }
    public final void setFocused(boolean v) { focused = v; }
    public final void onEnter(Runnable r) { onEnter = r; }
    public final void onChange(Runnable r) { onChange = r; }

    /** Replaces the content (filtered and truncated); does not fire onChange. */
    public final void setText(String s) {
        text.setLength(0);
        if (s == null) return;
        for (int i = 0; i < s.length() && text.codePointCount(0, text.length()) < maxChars; ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (filter.test(cp)) text.appendCodePoint(cp);
        }
    }

    public final void clear() {
        if (text.length() == 0) return;
        text.setLength(0);
        onChange.run();
    }

    private Rect clearButton() { return new Rect(bounds.right() - bounds.h(), bounds.y(), bounds.h(), bounds.h()); }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float focusK = f.anim(this, "focus", focused, 160f, Easing.CUBIC_OUT);
        float hoverK = f.anim(this, "hover", f.hovered(bounds), 140f, Easing.CUBIC_OUT);
        Panels.field(c, t, bounds, Panels.controlRadius(t, bounds.h(), u), focusK, hoverK);

        float x = bounds.x() + 5f * u;
        if (leadingIcon != null) {
            int ic = Color.lerp(t.textMuted(), t.accentText(), focusK);
            Icons.draw(c, leadingIcon, bounds.x() + bounds.h() * 0.55f, bounds.centerY(), 6f * u, ic);
            x = bounds.x() + bounds.h() * 1.0f;
        }
        boolean showClear = clearable && text.length() > 0;
        float right = bounds.right() - (showClear ? bounds.h() : 4f * u);
        drawContent(f, new Rect(x, bounds.y(), Math.max(0f, right - x), bounds.h()));

        if (showClear) {
            Rect b = clearButton();
            float hk = f.anim(this, "clear", f.hovered(b), 120f, Easing.CUBIC_OUT);
            c.circle(b.centerX(), b.centerY(), b.h() * 0.32f, Color.mulAlpha(t.hover(), 0.5f + hk));
            Icons.draw(c, "clear", b.centerX(), b.centerY(), 4.4f * u, Color.lerp(t.textMuted(), t.textPrimary(), hk));
        }
    }

    /**
     * Draws the placeholder or the text plus the caret inside {@code area} (clipped to it), vertically centered.
     * Colors come from the Theme. Subclasses that paint their own surface call this for the text part.
     */
    protected final void drawContent(UiFrame f, Rect area) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float size = TEXT_SIZE * u;
        float x = area.x(), avail = area.w(), cy = area.centerY();

        c.pushClip(x, area.y(), avail, area.h());
        String q = text.toString();
        if (q.isEmpty()) {
            c.textMid(f.tr(placeholderKey), x, cy, size, t.textMuted(), FontStyle.REGULAR);
        } else {
            float w = c.width(q, size, FontStyle.REGULAR);
            float tx = x + Math.min(0f, avail - w - 1.5f * u);   // keep the end (caret) visible
            c.textMid(q, tx, cy, size, t.textPrimary(), FontStyle.REGULAR);
        }
        if (focused && (System.currentTimeMillis() / 530L) % 2L == 0L) {
            float w = q.isEmpty() ? 0f : c.width(q, size, FontStyle.REGULAR);
            float cx = x + Math.min(0f, avail - w - 1.5f * u) + w + 0.5f * u;
            c.vLine(cx, cy - 3f * u, 6f * u, Math.max(c.hairline(), 0.5f), t.accentText());
        }
        c.popClip();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        if (clearable && text.length() > 0 && clearButton().contains(x, y)) {
            clear();
            focused = true;
            return true;
        }
        focused = bounds.contains(x, y);
        return focused;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (!focused) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (text.length() > 0) clear(); else focused = false;
                return true;
            }
            case GLFW.GLFW_KEY_BACKSPACE -> {
                int len = text.length();
                if (len > 0) {
                    text.setLength(len - Character.charCount(text.codePointBefore(len)));
                    onChange.run();
                }
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                onEnter.run();
                return true;
            }
            case GLFW.GLFW_KEY_V -> {
                if ((modifiers & GLFW.GLFW_MOD_CONTROL) == 0) return false;
                paste();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void paste() {
        String clip;
        try {
            clip = GLFW.glfwGetClipboardString(MinecraftClient.getInstance().getWindow().getHandle());
        } catch (RuntimeException e) {
            return;
        }
        if (clip == null) return;
        boolean changed = false;
        for (int i = 0; i < clip.length(); ) {
            int cp = clip.codePointAt(i);
            i += Character.charCount(cp);
            if (text.codePointCount(0, text.length()) >= maxChars) break;
            if (filter.test(cp)) { text.appendCodePoint(cp); changed = true; }
        }
        if (changed) onChange.run();
    }

    @Override
    public boolean charTyped(int cp) {
        if (!focused || !Character.isValidCodePoint(cp) || !filter.test(cp)) return false;
        if (text.codePointCount(0, text.length()) >= maxChars) return true;
        text.appendCodePoint(cp);
        onChange.run();
        return true;
    }
}
