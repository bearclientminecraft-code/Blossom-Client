package dev.blossom.client.gui.api;

/** Identity shown in the sidebar footer. Implemented against the real Minecraft session by the entrypoint. */
public interface PlayerInfo {
    /** @return the account name of the running game, or null/blank when it cannot be read (never a made-up name). */
    String name();

    /** @return the Minecraft version string (e.g. "1.21.11"). */
    String gameVersion();
}
