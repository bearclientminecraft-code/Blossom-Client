package dev.blossom.misc;

public interface MiscModule {
    String name();

    boolean isEnabled();

    void setEnabled(boolean enabled);

    /** Once per client tick, with a monotonic millisecond clock. */
    void onTick(long nowMs);

    /** Once per rendered frame (for smooth camera work), same clock as onTick. */
    default void onFrame(long nowMs) {
    }

    /** Raw key events; key codes are whatever your client uses (GLFW codes in vanilla). */
    default void onKey(int key, boolean down) {
    }

    /** Human readable last status for the UI or chat. */
    String status();
}
