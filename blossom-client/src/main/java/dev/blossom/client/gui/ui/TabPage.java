package dev.blossom.client.gui.ui;

/**
 * Content of one sidebar tab. A page is created when its tab is opened and dropped when another tab is opened.
 */
public abstract class TabPage extends UiComponent {
    public void onShow() {}
    public void onHide() {}

    /** True when the header shows the module search field for this page. */
    public boolean showsSearch() { return false; }

    /** True while the page wants raw key presses (text field focused, waiting for a key to bind). */
    public boolean capturesKeys() { return false; }

    /** Called when the user clicked somewhere else in the menu: drop focus / cancel waiting states. */
    public void blur() {}
}
