package dev.blossom.client.gui.ui;

import dev.blossom.client.gui.layout.Rect;

/**
 * Base of every GUI component. Layout is pushed from the parent ({@link #layout}); rendering and input are
 * pull/push with GUI-scaled coordinates. Input methods return true when the event was consumed.
 */
public abstract class UiComponent {
    protected Rect bounds = Rect.EMPTY;
    protected float u = 1f;

    public final void layout(Rect bounds, float u) {
        this.bounds = bounds;
        this.u = u;
        onLayout();
    }

    protected void onLayout() {}

    public Rect bounds() { return bounds; }

    public abstract void render(UiFrame frame);

    public boolean mouseClicked(double x, double y, int button) { return false; }
    public boolean mouseReleased(double x, double y, int button) { return false; }
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) { return false; }
    public boolean keyPressed(int key, int scancode, int modifiers) { return false; }
    public boolean charTyped(int codePoint) { return false; }
}
