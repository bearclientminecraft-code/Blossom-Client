package dev.blossom.client.gui.layout;

import dev.blossom.client.gui.nav.TabDefinition;
import dev.blossom.client.gui.nav.TabGroup;
import dev.blossom.client.gui.nav.TabRegistry;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure row layout of the sidebar: for every group one label row followed by one row per tab, plus the footer card.
 * Metrics (design units) are taken from the reference: first label at y = 24, label block 8, tab pitch 12, pill 11.
 */
public final class SidebarLayout {
    private SidebarLayout() {}

    public static final float TOP = 24f, LABEL_H = 8f, TAB_PITCH = 12f, TAB_H = 11f, PAD_X = 6.5f, GROUP_GAP = 3f;
    public static final float PROFILE_H = 22f, PROFILE_MARGIN = 5f;   // 22: room for name, Fabric version and UID

    public record Row(boolean label, String id, String nameKey, Rect rect) {}

    public static List<Row> compute(TabRegistry tabs, Rect sidebar, float u) {
        List<Row> rows = new ArrayList<>();
        float y = sidebar.y() + TOP * u;
        float x = sidebar.x() + PAD_X * u, w = sidebar.w() - 2f * PAD_X * u;
        for (TabGroup g : tabs.groups()) {
            rows.add(new Row(true, g.id(), g.nameKey(), new Rect(x, y, w, LABEL_H * u)));
            y += LABEL_H * u;
            for (TabDefinition t : g.tabs()) {
                rows.add(new Row(false, t.id(), t.nameKey(), new Rect(x, y, w, TAB_H * u)));
                y += TAB_PITCH * u;
            }
            y += GROUP_GAP * u;
        }
        return rows;
    }

    /** Compact player card pinned to the bottom of the sidebar. */
    public static Rect profile(Rect sidebar, float u) {
        float m = PROFILE_MARGIN * u, h = PROFILE_H * u;
        return new Rect(sidebar.x() + m, sidebar.bottom() - m - h, sidebar.w() - 2f * m, h);
    }
}
