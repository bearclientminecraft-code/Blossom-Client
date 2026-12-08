package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.NumberText;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.mc.text.FontStyle;
import org.lwjgl.glfw.GLFW;

import java.util.OptionalDouble;
import java.util.function.DoubleConsumer;

/**
 * Inline editor for a slider's number: clicking the number opens a small field in its place, the whole text is
 * selected, so the first typed character replaces it. Enter or a click elsewhere applies (the owner's setter clamps
 * and snaps to the step), Esc cancels, unparsable text changes nothing. One editor per page, one owner at a time.
 * The page calls {@link #place} + {@link #render} instead of drawing the value text while {@link #isEditing}.
 */
public final class ValueEditor {
    private static final int MAX_CHARS = 9;

    /** TextInput restricted to numbers, with "select all" behaviour right after it opens. */
    private static final class Field extends TextInput {
        private boolean selectAll;

        Field() { super("", MAX_CHARS, NumberText::allowedChar, null, false); }

        void begin(String text) {
            setText(text);
            setFocused(true);
            selectAll = !text.isEmpty();
        }

        @Override
        public void render(UiFrame f) {
            super.render(f);
            if (!selectAll) return;
            UiCanvas c = f.canvas();
            Theme t = f.theme();
            float size = 5.6f * u;
            float w = c.width(text(), size, FontStyle.REGULAR);
            Rect hi = new Rect(bounds.x() + 4.6f * u, bounds.y() + 1.3f * u, Math.min(w + 0.8f * u, bounds.w() - 8f * u), bounds.h() - 2.6f * u);
            c.fill(hi, CornerRadii.of(0.8f * u), Color.withAlpha(t.accent(), 0x55));
        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            boolean paste = key == GLFW.GLFW_KEY_V && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
            if (selectAll && (key == GLFW.GLFW_KEY_BACKSPACE || paste)) {
                setText("");
                selectAll = false;
                if (!paste) return true;
            }
            return super.keyPressed(key, scancode, modifiers);
        }

        @Override
        public boolean charTyped(int cp) {
            if (selectAll && NumberText.allowedChar(cp)) {
                setText("");
                selectAll = false;
            }
            return super.charTyped(cp);
        }
    }

    private final Field field = new Field();
    private Object owner;
    private DoubleConsumer apply;

    public boolean active() { return owner != null; }

    public boolean isEditing(Object o) { return owner != null && owner == o; }

    /** Starts editing for {@code o}; a running edit of another owner is applied first. */
    public void open(Object o, String initialText, DoubleConsumer onValue) {
        if (owner != null && owner != o) commit();
        owner = o;
        apply = onValue;
        field.begin(initialText);
    }

    public void place(Rect r, float u) { field.layout(r, u); }

    public void render(UiFrame f) { field.render(f); }

    /** @return true when the click is inside the field; a click anywhere else applies the edit and returns false. */
    public boolean mouseClicked(double x, double y, int button) {
        if (owner == null) return false;
        if (field.bounds().contains(x, y)) {
            field.mouseClicked(x, y, button);
            return true;
        }
        commit();
        return false;
    }

    /** Swallows every key while editing (Enter applies, Esc cancels). */
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (owner == null) return false;
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            commit();
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
        } else {
            field.keyPressed(key, scancode, modifiers);
        }
        return true;
    }

    public boolean charTyped(int cp) { return owner != null && field.charTyped(cp); }

    public void commit() {
        if (owner == null) return;
        DoubleConsumer a = apply;
        String text = field.text();
        cancel();
        OptionalDouble v = NumberText.parse(text);
        if (a != null && v.isPresent()) a.accept(v.getAsDouble());
    }

    public void cancel() {
        owner = null;
        apply = null;
        field.setFocused(false);
    }
}
