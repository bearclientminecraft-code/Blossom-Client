package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.ScrollMath;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.render.core.Color;
import dev.blossom.render.core.CornerRadii;
import dev.blossom.render.core.Easing;
import org.lwjgl.glfw.GLFW;

/** Smooth vertical scroll state plus a thin scroll bar. Offsets are in GUI pixels. */
public final class ScrollArea {
    private float target, contentH, viewH;

    public void setMetrics(float contentHeight, float viewHeight) {
        this.contentH = contentHeight;
        this.viewH = viewHeight;
        this.target = ScrollMath.clamp(target, contentH, viewH);
    }

    public void scrollBy(float delta) { target = ScrollMath.clamp(target + delta, contentH, viewH); }

    /**
     * Keyboard scrolling shared by the pages: Up/Down move by {@code lineStep}, Page Up/Down by {@code pageStep},
     * Home/End jump to the ends. Key repeat keeps it going while held. @return true when the key was a scroll key.
     */
    public boolean scrollKey(int key, float lineStep, float pageStep) {
        switch (key) {
            case GLFW.GLFW_KEY_UP -> scrollBy(-lineStep);
            case GLFW.GLFW_KEY_DOWN -> scrollBy(lineStep);
            case GLFW.GLFW_KEY_PAGE_UP -> scrollBy(-pageStep);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scrollBy(pageStep);
            case GLFW.GLFW_KEY_HOME -> scrollBy(-1_000_000f);
            case GLFW.GLFW_KEY_END -> scrollBy(1_000_000f);
            default -> { return false; }
        }
        return true;
    }

    public boolean scrollable() { return contentH > viewH + 0.5f; }

    /** Animated, clamped offset for this frame. */
    public float offset(UiFrame f) {
        return ScrollMath.clamp(f.anim(this, "scroll", target, 140f, Easing.CUBIC_OUT), contentH, viewH);
    }

    /** Thin bar at the right edge of {@code view}; drawn only when there is something to scroll. */
    public void drawBar(UiFrame f, Rect view, float u) {
        if (!scrollable()) return;
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        float len = ScrollMath.thumbLength(view.h(), contentH, 10f * u);
        float off = ScrollMath.thumbOffset(offset(f), contentH, view.h(), len);
        float w = 1.6f * u;
        c.fill(view.right() - w - 0.5f * u, view.y() + off, w, len, CornerRadii.of(w / 2f), Color.withAlpha(t.highlight(), 0xC0));
    }
}
