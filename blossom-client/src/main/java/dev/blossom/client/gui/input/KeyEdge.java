package dev.blossom.client.gui.input;

/**
 * Turns a polled key state into a single "open" event. The previous state is tracked on every call (also while a
 * screen is open), so closing the menu with the same key and holding it does not reopen the menu.
 */
public final class KeyEdge {
    private boolean previous;
    private boolean suppressed;

    /** @param down key currently held; @param canOpen the game is in a state where the menu may open (no screen open) */
    public boolean update(boolean down, boolean canOpen) {
        boolean rising = down && !previous;
        previous = down;
        if (suppressed) {
            if (!down) suppressed = false;
            return false;
        }
        return rising && canOpen;
    }

    /** Ignore the key until it has been released once (call when the menu was just closed by this key). */
    public void suppressUntilRelease() { suppressed = true; }
}
