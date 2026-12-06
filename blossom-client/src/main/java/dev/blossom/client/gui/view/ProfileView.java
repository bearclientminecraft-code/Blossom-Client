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

/**
 * Compact player card at the bottom-left of the sidebar: round initials avatar, the real account name and
 * "Fabric <game version>". When the name cannot be read it says so instead of showing an invented one.
 */
public final class ProfileView extends UiComponent {
    private final PlayerInfo player;

    public ProfileView(PlayerInfo player) { this.player = player; }

    @Override
    public void render(UiFrame f) {
        UiCanvas c = f.canvas();
        Theme t = f.theme();
        Panels.card(c, t, bounds, Panels.radius(t, 4.5f, u), 0f, 0f);

        String name = player.name();
        boolean known = name != null && !name.isBlank();
        String version = player.gameVersion();

        float ar = bounds.h() * 0.34f, ax = bounds.x() + bounds.h() * 0.5f, ay = bounds.centerY();
        c.circle(ax, ay, ar, t.secondary());
        c.ring(ax, ay, ar, c.hairline() * 1.3f, t.accent());
        String ini = known ? Initials.of(name) : "?";
        float is = 5.8f * u;
        c.textMid(ini, ax - c.width(ini, is, FontStyle.BOLD) / 2f, ay, is, Contrast.onColor(t.secondary()), FontStyle.BOLD);

        float tx = bounds.x() + bounds.h() * 0.5f + ar + 3f * u, avail = bounds.right() - 3f * u - tx;
        String shown = c.fit(known ? name : f.tr("profile.unknown"), 5.5f * u, FontStyle.BOLD, avail);
        c.textMid(shown, tx, bounds.y() + bounds.h() * 0.37f, 5.5f * u, known ? t.textPrimary() : t.textSecondary(), FontStyle.BOLD);
        String sub = c.fit(f.fmt("profile.fabric", version == null ? "" : version).trim(), 4.5f * u, FontStyle.REGULAR, avail);
        c.textMid(sub, tx, bounds.y() + bounds.h() * 0.68f, 4.5f * u, t.textMuted(), FontStyle.REGULAR);
    }
}
