package dev.blossom.misc;

import dev.blossom.visuals.hud.HudNotifications;

/** Routes Misc module notices into the Blossom HUD notification queue ("Title: message"). Level is not shown separately. */
public final class HudNotifier implements Notifier {
    @Override
    public void notify(Level level, String title, String message) {
        HudNotifications.push(title + ": " + message, null);
    }
}
