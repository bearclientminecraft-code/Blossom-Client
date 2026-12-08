package dev.blossom.client.gui.view;

import dev.blossom.client.gui.api.PlayerInfo;
import dev.blossom.client.gui.layout.Initials;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.theme.Contrast;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.ui.Panels;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiComponent;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.render.mc.text.FontStyle;

import java.util.function.IntSupplier;

/**
 * Compact player card at the bottom-left of the sidebar: round initials avatar, the real account name,
 * "Fabric <game version>" and, once the user has typed {@code .uid <number>}, a third line "UID <number>".
 * When the name cannot be read it says so instead of showing an invented one.
 */
public final class ProfileView extends UiComponent {
    private static final float AVATAR_BASE_H = 17f;   // the avatar keeps the size it had on the two-line card

    private final PlayerInfo player;
    private final IntSupplier uid;

    /** @param uid the user's UID, or a negative number when it is not set */
    public ProfileView(PlayerInfo player, IntSupplier uid) {
        this.player = player;
        this.uid = uid;
    }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, bounds, Panels.radius(t, 4.5f, u), 0f, 0f);

        String name = player.name();
        boolean known = name != null && !name.isBlank();
        String version = player.gameVersion();

        float base = AVATAR_BASE_H * u;
        float ar = base * 0.34f, ax = bounds.x() + base * 0.5f, ay = bounds.centerY();
        c.circle(ax, ay, ar, t.secondary());
        c.ring(ax, ay, ar, c.hairline() * 1.3f, t.accent());
        String ini = known ? Initials.of(name) : "?";
        float is = 5.8f * u;
        c.textMid(ini, ax - c.width(ini, is, FontStyle.BOLD) / 2f, ay, is, Contrast.onColor(t.secondary()), FontStyle.BOLD);

        float tx = bounds.x() + base * 0.5f + ar + 3f * u, avail = bounds.right() - 3f * u - tx;
        int id = uid.getAsInt();
        boolean hasUid = id >= 0;
        // two lines as before, or three when a UID is set (name / Fabric version / UID)
        float nameY = bounds.y() + bounds.h() * (hasUid ? 0.27f : 0.37f);
        float verY = bounds.y() + bounds.h() * (hasUid ? 0.52f : 0.68f);
        String shown = c.fit(known ? name : f.tr("profile.unknown"), 5.5f * u, FontStyle.BOLD, avail);
        c.textMid(shown, tx, nameY, 5.5f * u, known ? t.textPrimary() : t.textSecondary(), FontStyle.BOLD);
        String sub = c.fit(f.fmt("profile.fabric", version == null ? "" : version).trim(), 4.5f * u, FontStyle.REGULAR, avail);
        c.textMid(sub, tx, verY, 4.5f * u, t.textMuted(), FontStyle.REGULAR);
        if (hasUid) {
            String uidText = c.fit(f.fmt("profile.uid", id), 4.5f * u, FontStyle.BOLD, avail);
            c.textMid(uidText, tx, bounds.y() + bounds.h() * 0.77f, 4.5f * u, t.accentText(), FontStyle.BOLD);
        }
    }
}
