package dev.blossom.client.gui;

import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.api.PlayerInfo;
import dev.blossom.client.gui.config.GuiConfig;
import dev.blossom.client.gui.i18n.Localization;
import dev.blossom.client.gui.i18n.LocalizationManager;
import dev.blossom.client.gui.input.KeyEdge;
import dev.blossom.client.gui.input.KeyNames;
import dev.blossom.client.gui.layout.Initials;
import dev.blossom.client.gui.layout.MenuLayout;
import dev.blossom.client.gui.layout.SearchBarLayout;
import dev.blossom.client.gui.layout.LogoLayout;
import dev.blossom.client.gui.layout.GlyphGeometry;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.layout.ScrollMath;
import dev.blossom.client.gui.layout.SettingsMetrics;
import dev.blossom.client.gui.layout.SidebarLayout;
import dev.blossom.client.gui.layout.TextFit;
import dev.blossom.client.gui.layout.ThemeGridLayout;
import dev.blossom.client.gui.module.DemoModules;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.ModuleRegistry;
import dev.blossom.client.gui.module.ModuleSearch;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.client.gui.nav.DefaultTabs;
import dev.blossom.client.gui.nav.TabDefinition;
import dev.blossom.client.gui.nav.TabGroup;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.profile.ConfigName;
import dev.blossom.client.gui.profile.ProfileCodec;
import dev.blossom.client.gui.profile.ProfileData;
import dev.blossom.client.gui.profile.ProfileException;
import dev.blossom.client.gui.profile.ProfileStore;
import dev.blossom.client.gui.theme.AccentTheme;
import dev.blossom.client.gui.theme.AccentThemeManager;
import dev.blossom.client.gui.theme.Appearance;
import dev.blossom.client.gui.theme.ResolvedTheme;
import dev.blossom.client.gui.theme.SurfaceTint;
import dev.blossom.client.gui.theme.BlossomTheme;
import dev.blossom.client.gui.theme.Contrast;
import dev.blossom.client.gui.theme.Theme;
import dev.blossom.client.gui.theme.ThemeEngine;
import dev.blossom.client.gui.theme.AccentPalette;
import dev.blossom.client.gui.theme.VisualSurface;
import dev.blossom.client.gui.theme.VisualTheme;
import dev.blossom.client.gui.theme.VisualThemeManager;
import dev.blossom.render.core.Color;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

/** Dependency-free checks for the pure GUI classes (no Minecraft). Run: gradle guiSelfTest. Exit code 1 on failure. */
public final class GuiSelfTest {
    private static int failures, checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    public static void main(String[] args) throws Exception {
        GuiLog.sink(s -> {});   // expected warnings (corrupted files) are not test output
        layout(); logo(); searchBar(); sidebar(); tabs(); themes(); contrast(); transitions(); settings(); modules(); search();
        codec(); names(); store(); context(); persistence(); i18n(); keys(); misc();
        appearance();
        stage2();
        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }

    // ---------------------------------------------------------------- layout
    static void layout() {
        int[][] sizes = {{240, 135}, {320, 180}, {427, 240}, {480, 270}, {640, 360}, {854, 480}, {960, 540}, {1280, 720}, {2560, 1440}, {400, 400}};
        for (int[] s : sizes) {
            MenuLayout l = MenuLayout.compute(s[0], s[1], 0f);
            Rect w = l.window();
            String tag = s[0] + "x" + s[1];
            check(w.x() >= 0 && w.y() >= 0 && w.right() <= s[0] && w.bottom() <= s[1], tag + " window inside screen");
            check(Math.abs(w.w() / w.h() - MenuLayout.BASE_W / MenuLayout.BASE_H) < 0.02f, tag + " aspect kept");
            check(Math.abs(w.centerX() - s[0] / 2f) <= 1f, tag + " centered horizontally");
            check(w.centerY() <= s[1] / 2f + 0.5f, tag + " not below the geometric center");
            check(Math.abs(l.sidebar().w() + l.content().w() - w.w()) < 0.01f, tag + " sidebar + content = window");
            check(Math.abs(l.header().h() + l.content().h() - w.h()) < 0.01f, tag + " header + content = window height");
            check(l.search().right() <= w.right() && l.search().x() > l.header().x(), tag + " search inside header");
            check(l.search().bottom() <= l.header().bottom() && l.search().y() >= l.header().y(), tag + " search inside header vertically");
            check(l.title().w() > 0 && l.title().h() == l.header().h(), tag + " title area");
        }
        MenuLayout a = MenuLayout.compute(960, 540, 0f), b = MenuLayout.compute(960, 540, 10f);
        check(b.window().y() > a.window().y() && b.window().x() == a.window().x(), "slide offsets only y");
        check(MenuLayout.compute(960, 540, 0f).u() > MenuLayout.compute(480, 270, 0f).u(), "u grows with GUI size");
    }

    // ---------------------------------------------------------------- logo (top panel, sidebar part)
    static void logo() {
        int[][] sizes = {{240, 135}, {320, 180}, {427, 240}, {640, 360}, {854, 480}, {960, 540}, {1280, 720}, {1920, 1080}, {2560, 1440}, {400, 400}};
        float bInkEm = GlyphGeometry.BLACKSWORD_B_INK_RIGHT_EM - GlyphGeometry.BLACKSWORD_B_INK_LEFT_EM;
        float worstSpare = Float.MAX_VALUE;
        for (int[] s : sizes) {
            MenuLayout l = MenuLayout.compute(s[0], s[1], 0f);
            float u = l.u();
            String tag = s[0] + "x" + s[1] + " (u=" + u + ")";
            Rect lg = l.logo();
            check(lg.x() >= l.sidebar().x() && lg.right() <= l.sidebar().right() - 5f * u, tag + " logo rectangle inside the sidebar with >= 5u right margin");
            check(lg.y() >= l.window().y() && lg.bottom() <= l.header().bottom(), tag + " logo inside the top panel vertically");
            check(Math.abs(lg.centerY() - (l.window().y() + MenuLayout.HEADER_H / 2f * u)) < 0.01f, tag + " logo is centered on the header center line");
            check(Math.abs(lg.centerY() - l.search().centerY()) < 0.6f * u, tag + " logo and search share one center line (" + lg.centerY() + " vs " + l.search().centerY() + ")");
            check(lg.right() <= l.search().x(), tag + " logo ends before the search slot starts");
            check(lg.bottom() < l.sidebar().y() + SidebarLayout.TOP * u, tag + " logo ends above the first sidebar row");

            // real text widths: B ink + gap + "Blossom Client" at its size must fit the rectangle WITHOUT shrinking
            float bInk = bInkEm * LogoLayout.B_SIZE * u, gap = LogoLayout.GAP * u, text = GlyphGeometry.BRAND_BOLD_ADVANCE_EM * LogoLayout.TITLE_SIZE * u;
            LogoLayout.Fit fit = LogoLayout.fit(lg.w(), bInk, gap, text);
            check(fit.scale() == 1f, tag + " logo needs no shrinking (total " + (bInk + gap + text) + " <= " + lg.w() + ")");
            worstSpare = Math.min(worstSpare, (lg.w() - (bInk + gap + text)) / u);
            // vertical: ink of B (Blacksword) around the center line stays inside the logo rectangle
            float bs = LogoLayout.B_SIZE * u;
            float inkHalf = 0.52f * bs;   // Blacksword B ink spans -0.220..0.820 em around the center 0.300 em
            check(lg.centerY() - inkHalf >= lg.y() && lg.centerY() + inkHalf <= lg.bottom(), tag + " ink of B (1.04 em tall) fits the logo rectangle vertically");
            check(lg.centerY() - inkHalf > l.window().y(), tag + " logo not clipped by the window top");
        }
        check(worstSpare >= 1.0f, "logo leaves at least 1 design unit of spare width (spare " + worstSpare + ")");

        // the shrink guard keeps proportions and never exceeds the width
        LogoLayout.Fit a = LogoLayout.fit(50f, 10f, 3f, 60f);
        check(Math.abs(a.scale() - 50f / 73f) < 1e-6f && Math.abs(a.totalWidth() - 50f) < 1e-4f, "fit shrinks uniformly to the available width");
        check(LogoLayout.fit(100f, 10f, 3f, 60f).scale() == 1f, "fit does not enlarge");
        check(LogoLayout.fit(0f, 10f, 3f, 60f).scale() == 1f && LogoLayout.fit(Float.NaN, 10f, 3f, 60f).scale() == 1f, "fit survives a zero/NaN width");
    }

    // ---------------------------------------------------------------- search bar geometry
    static void searchBar() {
        int[][] sizes = {{240, 135}, {320, 180}, {427, 240}, {640, 360}, {960, 540}, {1920, 1080}, {2560, 1440}, {400, 400}};
        float[] ks = {0f, 0.1f, 0.25f, 0.5f, 0.75f, 0.9f, 1f};
        for (int[] s : sizes) {
            MenuLayout l = MenuLayout.compute(s[0], s[1], 0f);
            Rect slot = l.search(), hdr = l.header();
            String tag = s[0] + "x" + s[1];
            check(slot.x() >= hdr.x() && slot.right() <= hdr.right() && slot.y() >= hdr.y() && slot.bottom() <= hdr.bottom(), tag + " search slot inside the header");
            check(slot.h() <= hdr.h() * 0.7f, tag + " search is a small control (slot " + slot.h() + " of header " + hdr.h() + ")");
            float prevW = -1f;
            for (float k : ks) {
                SearchBarLayout.Geometry g = SearchBarLayout.compute(slot, k, true);
                Rect b = g.bar();
                String kt = tag + " k=" + k;
                check(b.x() == slot.x() && b.y() == slot.y() && b.h() == slot.h() && b.right() <= slot.right() + 1e-3f, kt + " bar stays in the slot, anchored left");
                check(b.w() >= prevW, kt + " width grows monotonically");
                prevW = b.w();
            }
            Rect c0 = SearchBarLayout.bar(slot, 0f), c1 = SearchBarLayout.bar(slot, 1f);
            check(c0.w() == c0.h(), tag + " closed bar is a circle");
            check(c1.w() == slot.w(), tag + " open bar is exactly the slot");
            check(SearchBarLayout.bar(slot, -3f).w() == c0.w() && SearchBarLayout.bar(slot, 7f).w() == slot.w(), tag + " k is clamped");
            check(SearchBarLayout.hit(c0, c0.centerX(), c0.centerY()) && !SearchBarLayout.hit(c0, c0.x() + 0.01f, c0.y() + 0.01f), tag + " hit test of the closed bar is a circle");
            check(SearchBarLayout.hit(c1, c1.x() + 1f, c1.centerY()) && !SearchBarLayout.hit(c1, c1.right() + 1f, c1.centerY()), tag + " hit test of the open bar is its rectangle");

            for (boolean clear : new boolean[] {false, true}) {
                SearchBarLayout.Geometry g = SearchBarLayout.compute(slot, 1f, clear);
                Rect b = g.bar();
                String ct = tag + " open clear=" + clear;
                check(inside(g.icon(), b) && inside(g.collapse(), b) && inside(g.text(), b) && (!clear || inside(g.clear(), b)), ct + " every part inside the bar");
                check(g.text().w() > 10f * l.u(), ct + " text area is usable (" + g.text().w() + ")");
                check(g.icon().right() <= g.text().x() + 1e-3f && g.text().right() <= (clear ? g.clear().x() : g.collapse().x()) + 1e-3f, ct + " icon | text | buttons do not overlap");
                check(!clear || g.clear().right() <= g.collapse().x() + 1e-3f, ct + " clear sits left of collapse");
                float iconInk = SearchBarLayout.ICON_SIZE * l.u();
                check(Math.abs(g.icon().centerX() - (b.x() + b.h() / 2f)) < 1e-3f && iconInk <= g.icon().w() * 0.6f, ct + " magnifier centered in a square with margin");
            }
        }
        Rect r = new Rect(10, 20, 13, 13);
        Rect sc = SearchBarLayout.scaled(r, 0.9f);
        check(Math.abs(sc.centerX() - r.centerX()) < 1e-4f && Math.abs(sc.centerY() - r.centerY()) < 1e-4f && Math.abs(sc.w() - 11.7f) < 1e-4f, "scaled keeps the center");
    }

    static boolean inside(Rect a, Rect b) { return a.x() >= b.x() - 1e-3f && a.y() >= b.y() - 1e-3f && a.right() <= b.right() + 1e-3f && a.bottom() <= b.bottom() + 1e-3f; }

    static void sidebar() {
        TabRegistry reg = DefaultTabs.create();
        for (int[] s : new int[][] {{240, 135}, {427, 240}, {960, 540}, {2560, 1440}}) {
            MenuLayout l = MenuLayout.compute(s[0], s[1], 0f);
            List<SidebarLayout.Row> rows = SidebarLayout.compute(reg, l.sidebar(), l.u());
            String tag = s[0] + "x" + s[1];
            check(rows.size() == 2 + 8, tag + " 2 labels + 8 tabs, got " + rows.size());
            Rect prev = null;
            boolean ordered = true, inside = true;
            for (SidebarLayout.Row r : rows) {
                if (prev != null && r.rect().y() < prev.y()) ordered = false;
                if (r.rect().bottom() > l.sidebar().bottom() || r.rect().x() < l.sidebar().x() || r.rect().right() > l.sidebar().right()) inside = false;
                prev = r.rect();
            }
            check(ordered, tag + " rows go top to bottom");
            check(inside, tag + " rows fit inside the sidebar");
            Rect profile = SidebarLayout.profile(l.sidebar(), l.u());
            check(profile.y() >= prev.bottom() + 2f * l.u(), tag + " player card below the last tab (gap " + (profile.y() - prev.bottom()) + ")");
            check(profile.x() >= l.sidebar().x() && profile.right() <= l.sidebar().right() && profile.bottom() <= l.sidebar().bottom(), tag + " player card inside the sidebar");
        }
    }

    static void tabs() {
        TabRegistry reg = DefaultTabs.create();
        List<String> ids = new ArrayList<>();
        for (TabDefinition t : reg.allTabs()) ids.add(t.id());
        check(ids.equals(List.of("combat", "movement", "visual", "player", "misc", "settings", "themes", "config")), "tab order " + ids);
        check(reg.firstTab() != null && reg.firstTab().id().equals("combat"), "first tab");
        check(reg.findTab("config") != null && reg.findTab("nope") == null && reg.findTab(null) == null, "findTab");
        boolean icons = true;
        for (TabDefinition t : reg.allTabs()) icons &= !t.icon().isBlank();
        check(icons, "every tab has an icon id");
        check(reg.groups().size() == 2 && reg.groups().get(0).tabs().size() == 5 && reg.groups().get(1).tabs().size() == 3, "5 categories + 3 sections");
        for (ModuleCategory c : ModuleCategory.values()) check(reg.findTab(c.tabId()) != null, "category tab exists: " + c);
        boolean threw = false;
        try { reg.addGroup(new TabGroup("x", "k", List.of(new TabDefinition("misc", "k")))); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "duplicate tab id rejected");
        check(new TabRegistry().firstTab() == null, "empty registry has no first tab");
    }

    // ---------------------------------------------------------------- themes
    static void themes() {
        AccentTheme b = BlossomTheme.THEME;
        AccentPalette p = b.palette();
        check(p.background() == 0xFF2A1A1E && p.secondary() == 0xFF5A2F3E && p.accent() == 0xFFD9739A
            && p.lightAccent() == 0xFFF2B8C6 && p.highlight() == 0xFFE8C27A, "Blossom hex values");
        check(p.asArray().length == 5, "five swatches");
        AtomicLong clock = new AtomicLong();
        AccentThemeManager am = new AccentThemeManager(b, clock::get);
        check(am.current() == b && am.all().size() == 1, "Blossom is the default and the only theme");
        AccentTheme extra = new AccentTheme("mint", "theme.mint", new AccentPalette(0xFF101A16, 0xFF1F4A3A, 0xFF4CC9A0, 0xFFA8EBD6, 0xFFE8D27A));
        am.register(extra);
        check(am.all().size() == 2 && am.all().get(1) == extra, "registered theme appears in the list");
        boolean dup = false;
        try { am.register(extra); } catch (IllegalArgumentException e) { dup = true; }
        check(dup, "duplicate accent id rejected");
        check(!am.set("unknown") && am.current() == b, "unknown accent id ignored");
        check(am.set("mint") && am.current() == extra, "accent switch");

        // independence of the two managers
        ThemeEngine eng = ThemeEngine.create(VisualTheme.DARK, "blossom", clock::get);
        eng.visual().set(VisualTheme.LIGHT);
        check(eng.accent().current() == BlossomTheme.THEME, "switching Visual Theme keeps the accent theme");
        eng.accent().register(extra);
        eng.accent().set("mint");
        check(eng.visual().current() == VisualTheme.LIGHT, "switching Accent Theme keeps the visual theme");
        check(VisualTheme.byId("liquid") == VisualTheme.LIQUID_GLASS && VisualTheme.byId("x") == null && VisualTheme.byId(null) == null, "visual ids");
    }

    static void contrast() {
        check(Math.abs(Contrast.ratio(0xFFFFFFFF, 0xFF000000) - 21.0) < 0.01, "contrast white/black = 21");
        check(Contrast.ratio(0xFF777777, 0xFF777777) == 1.0, "contrast of equal colors = 1");
        for (VisualTheme v : VisualTheme.values()) {
            for (AccentTheme a : List.of(BlossomTheme.THEME)) {
                Theme t = new dev.blossom.client.gui.theme.ResolvedTheme(v.surface(), a.palette());
                int base = v.surface().base();
                String tag = v + " + " + a.id();
                check(Contrast.ratio(Color.withAlpha(t.textPrimary(), 255), base) >= 7.0, tag + " primary text AAA " + Contrast.ratio(t.textPrimary(), base));
                check(Contrast.ratio(t.accentText(), base) >= 4.5, tag + " accent text AA " + Contrast.ratio(t.accentText(), base));
                check(Contrast.ratio(t.highlightStrong(), base) >= 3.0, tag + " highlight glyph >= 3 " + Contrast.ratio(t.highlightStrong(), base));
                check(Contrast.ratio(t.onAccent(), t.accent()) >= 4.5, tag + " text on accent fill " + Contrast.ratio(t.onAccent(), t.accent()));
                check(Contrast.ratio(t.danger(), base) >= 3.0, tag + " danger color visible");
            }
        }
        // a very light accent on a light surface must be darkened, on a dark surface left alone
        int pale = 0xFFF2B8C6;
        check(Contrast.ratio(Contrast.ensure(pale, 0xFFF3F4F7, 4.5), 0xFFF3F4F7) >= 4.5, "ensure darkens on light surface");
        check(Contrast.ensure(pale, 0xFF101014, 4.5) == pale, "ensure keeps a readable color");
    }

    static void transitions() {
        AtomicLong clock = new AtomicLong(1_000L);
        VisualThemeManager v = new VisualThemeManager(VisualTheme.DARK, clock::get);
        check(v.surface().equals(VisualTheme.DARK.surface()), "no transition at start");
        check(v.set(VisualTheme.LIGHT) && !v.set(VisualTheme.LIGHT), "set returns whether it changed");
        check(v.surface().equals(VisualTheme.DARK.surface()), "transition starts at the old surface");
        clock.addAndGet(VisualThemeManager.TRANSITION_NANOS / 2);
        VisualSurface mid = v.surface();
        check(mid.textPrimary() != VisualTheme.DARK.surface().textPrimary() && mid.textPrimary() != VisualTheme.LIGHT.surface().textPrimary(), "mid-transition blends colors");
        clock.addAndGet(VisualThemeManager.TRANSITION_NANOS);
        check(v.surface().equals(VisualTheme.LIGHT.surface()) && !v.transitioning(), "transition ends at the new surface");
        // switching in the middle continues from what is displayed (no jump)
        v.set(VisualTheme.LIQUID_GLASS);
        clock.addAndGet(VisualThemeManager.TRANSITION_NANOS / 3);
        VisualSurface before = v.surface();
        v.set(VisualTheme.DARK);
        check(v.surface().equals(before), "retarget starts from the displayed surface");
        check(VisualTheme.LIQUID_GLASS.surface().glass() == 1f && VisualTheme.DARK.surface().glass() == 0f && VisualTheme.LIGHT.surface().glass() == 0f, "only Liquid Glass is glass");
        check(Color.a(VisualTheme.LIQUID_GLASS.surface().windowFlat()) == 0 && Color.a(VisualTheme.DARK.surface().windowFlat()) > 200, "liquid window is see-through, dark is nearly opaque");
    }

    // ---------------------------------------------------------------- settings / modules
    static void settings() {
        NumberSetting n = new NumberSetting("range", "k", 3.0, 1.0, 6.0, 0.5);
        n.set(3.74);
        check(n.value() == 3.5, "number snaps to step: " + n.value());
        n.set(99); check(n.value() == 6.0, "number clamps high");
        n.set(-4); check(n.value() == 1.0, "number clamps low");
        n.set(Double.NaN); check(n.value() == 1.0, "NaN ignored");
        check(!n.deserialize("abc") && !n.deserialize("NaN") && !n.deserialize(null) && n.value() == 1.0, "invalid number text keeps the value");
        check(n.deserialize("2.25") && n.value() == 2.5, "number text is snapped: " + n.value());
        n.setFraction(0.5f); check(Math.abs(n.value() - 3.5) < 1e-9 && Math.abs(n.fraction() - 0.5f) < 1e-6, "fraction round trip");
        check(new NumberSetting("a", "k", 0.6, 0, 1, 0.05).display().equals("0.60") && new NumberSetting("a", "k", 50, 0, 100, 5).display().equals("50"), "display decimals follow the step");
        boolean threw = false;
        try { new NumberSetting("a", "k", 0, 5, 5, 1); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "empty number range rejected");

        BooleanSetting b = new BooleanSetting("only", "k", true);
        check(b.serialize().equals("true") && b.deserialize("false") && !b.value() && !b.deserialize("yes") && !b.value(), "boolean text");

        ModeSetting m = new ModeSetting("style", "k", List.of(new ModeSetting.Option("a", "A"), new ModeSetting.Option("b", "B"), new ModeSetting.Option("c", "C")), "b");
        check(m.get().equals("b"), "mode default");
        m.next(); m.next(); check(m.get().equals("a"), "mode wraps forward");
        m.previous(); check(m.get().equals("c"), "mode wraps backward");
        check(!m.deserialize("zzz") && m.get().equals("c") && m.deserialize("a") && m.get().equals("a"), "mode text");
        m.reset(); check(m.get().equals("b"), "mode reset");
        threw = false;
        try { new ModeSetting("x", "k", List.of(new ModeSetting.Option("a", "A")), "a"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "single-option mode rejected");
        threw = false;
        try { new BooleanSetting("bad id", "k", true); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "setting id with a space rejected");

        List<Setting<?>> none = List.of();
        check(SettingsMetrics.panelHeight(none) == 0f && SettingsMetrics.cardHeight(none, 1f) == SettingsMetrics.HEADER_H, "no settings -> no panel, card never grows");
        List<Setting<?>> two = List.of(b, n);
        float full = SettingsMetrics.cardHeight(two, 1f);
        check(SettingsMetrics.cardHeight(two, 0f) == SettingsMetrics.HEADER_H && full > SettingsMetrics.HEADER_H && SettingsMetrics.cardHeight(two, 0.5f) < full, "card height follows expansion");
    }

    static void modules() {
        ModuleRegistry reg = new ModuleRegistry();
        String[] names = {"Zeta", "alpha", "Mid", "beta", "Alpha2", "Beta"};
        int i = 0;
        for (String n : names) reg.register(new Module("m" + i++, n, "", ModuleCategory.COMBAT, List.of(), null));
        reg.register(new Module("v1", "Visual One", "", ModuleCategory.VISUAL, List.of(), null));
        List<String> got = new ArrayList<>();
        for (ModuleDescriptor m : reg.modules("combat")) got.add(m.name());
        check(got.equals(List.of("alpha", "Alpha2", "beta", "Beta", "Mid", "Zeta")), "A-Z order, case-insensitive: " + got);
        int rev = reg.revision();
        reg.register(new Module("m9", "Aardvark", "", ModuleCategory.COMBAT, List.of(), null));
        check(reg.modules("combat").get(0).name().equals("Aardvark") && reg.revision() == rev + 1, "new module is inserted in sorted position");
        check(reg.modules("visual").size() == 1 && reg.modules("movement").isEmpty() && reg.modules("settings").isEmpty(), "categories are separate; non-category tabs have none");
        check(reg.all().size() == 8 && reg.all().get(0).name().equals("Aardvark"), "global list sorted too");
        boolean threw = false;
        try { reg.register(new Module("m1", "Dup", "", ModuleCategory.MISC, List.of(), null)); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "duplicate module id rejected");

        List<Boolean> toggles = new ArrayList<>();
        Module m = new Module("t", "T", "", ModuleCategory.MISC, List.of(), toggles::add);
        m.setEnabled(true); m.setEnabled(true); m.setEnabled(false);
        check(toggles.equals(List.of(true, false)), "toggle callback fires only on changes");
        Module bad = new Module("bad", "Bad", "", ModuleCategory.MISC, List.of(), v -> { throw new IllegalStateException("boom"); });
        bad.setEnabled(true);
        check(bad.enabled(), "a failing module callback does not break the GUI");
        threw = false;
        try { new Module("x y", "N", "", ModuleCategory.MISC, List.of(), null); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "module id with a space rejected");

        ModuleRegistry demo = new ModuleRegistry();
        DemoModules.register(demo::register);
        check(demo.all().size() == 8, "demo set size");
        boolean sorted = true;
        for (ModuleCategory c : ModuleCategory.values()) {
            List<ModuleDescriptor> l = demo.modules(c);
            List<ModuleDescriptor> copy = new ArrayList<>(l);
            copy.sort(ModuleRegistry.ORDER);
            sorted &= copy.equals(l);
        }
        check(sorted, "demo modules come out sorted although registered unsorted");
        boolean plainHasNoSettings = demo.find("demo_plain").settings().isEmpty() && !demo.find("demo_mixed").settings().isEmpty();
        check(plainHasNoSettings, "demo module without settings has an empty list");
    }

    static void search() {
        ModuleRegistry reg = new ModuleRegistry();
        DemoModules.register(reg::register);
        check(ModuleSearch.filter(reg.all(), "").size() == 8, "empty query keeps everything");
        check(ModuleSearch.filter(reg.all(), "  DEMO ").size() == 8, "case-insensitive and trimmed");
        List<ModuleDescriptor> r = ModuleSearch.filter(reg.all(), "sl");
        check(r.size() == 1 && r.get(0).id().equals("demo_slider"), "substring match across categories");
        check(ModuleSearch.filter(reg.all(), "zzz").isEmpty(), "no match -> empty");
        check(ModuleSearch.filter(reg.all(), "MIX").get(0).name().equals("Mixed Demo"), "uppercase query");
        List<ModuleDescriptor> m = ModuleSearch.filter(reg.all(), "o");
        boolean sorted = true;
        for (int i = 1; i < m.size(); i++) sorted &= ModuleRegistry.ORDER.compare(m.get(i - 1), m.get(i)) <= 0;
        check(sorted && m.size() > 1, "results stay A-Z");
        check(ModuleSearch.normalize(null).isEmpty(), "null query");
    }

    // ---------------------------------------------------------------- profiles
    static void codec() throws ProfileException {
        ProfileData d = new ProfileData("liquid", "blossom", "de", 345, "themes",
            Map.of("a", true, "b", false), Map.of("a", Map.of("range", "3.5", "style", "pulse")), 0);
        Properties p = ProfileCodec.encode(d);
        ProfileData back = ProfileCodec.decode(p);
        check(back.visualTheme().equals("liquid") && back.accentTheme().equals("blossom") && back.language().equals("de")
            && back.menuKey() == 345 && back.lastTab().equals("themes"), "scalar round trip");
        check(back.enabled().equals(Map.of("a", true, "b", false)) && back.settings().equals(Map.of("a", Map.of("range", "3.5", "style", "pulse"))), "module round trip");
        check(back.ignored() == 0, "nothing ignored in a clean file");

        Properties bad = new Properties();
        bad.setProperty("format", "1");
        bad.setProperty("menuKey", "abc");
        bad.setProperty("module.x.enabled", "maybe");
        bad.setProperty("module..enabled", "true");
        bad.setProperty("module.y.other", "1");
        bad.setProperty("module.ok.enabled", "true");
        ProfileData lenient = ProfileCodec.decode(bad);
        check(lenient.menuKey() == null && lenient.enabled().equals(Map.of("ok", true)) && lenient.ignored() == 4, "bad entries are skipped and counted: " + lenient.ignored());

        for (String f : new String[] {null, "abc", "0", "99"}) {
            Properties q = new Properties();
            if (f != null) q.setProperty("format", f);
            boolean threw = false;
            try { ProfileCodec.decode(q); } catch (ProfileException e) { threw = e.messageKey().startsWith("config.err."); }
            check(threw, "format " + f + " rejected");
        }
    }

    static void names() {
        check(ConfigName.validate("My Config_1-b").ok() && ConfigName.validate("  Trim  ").name().equals("Trim"), "valid names");
        check(ConfigName.validate("\u041c\u043e\u0439 \u043a\u043e\u043d\u0444\u0438\u0433").ok(), "Cyrillic names");
        String[] bad = {"", "   ", "a/b", "a\\b", "..", "a.b", "con", "NUL", "com1", "a:b", "x".repeat(25), "tab\there", "q?", "a*"};
        for (String s : bad) check(!ConfigName.validate(s).ok(), "rejected: '" + s.replace("\t", "\\t") + "'");
        check(ConfigName.validate("x".repeat(24)).ok(), "24 characters allowed");
        check(ConfigName.validate(null).errorKey().equals("config.err.name_empty"), "null name");
    }

    static void store() throws IOException {
        Path dir = Files.createTempDirectory("blossom-store");
        ProfileStore s = new ProfileStore(dir.resolve("configs"));
        check(s.list().isEmpty() && !s.exists("a"), "missing directory is an empty list");
        Properties ok = ProfileCodec.encode(new ProfileData("dark", "blossom", "en", 344, "combat", Map.of(), Map.of(), 0));
        try { s.save("Beta", ok); s.save("alpha", ok); } catch (ProfileException e) { check(false, "save failed " + e); }
        Files.writeString(dir.resolve("configs").resolve("Broken.properties"), "language=\\uZZZZ\n");
        Files.writeString(dir.resolve("configs").resolve("NotMine.properties"), "a=b\n");
        Files.writeString(dir.resolve("configs").resolve("..evil.properties"), "format=1\n");
        Files.write(dir.resolve("configs").resolve("Huge.properties"), new byte[(int) ProfileStore.MAX_FILE_BYTES + 10]);
        Files.writeString(dir.resolve("configs").resolve("readme.txt"), "x");
        List<ProfileStore.Entry> list = s.list();
        List<String> names = new ArrayList<>();
        for (ProfileStore.Entry e : list) names.add(e.name() + (e.valid() ? "" : "!"));
        check(names.equals(List.of("alpha", "Beta", "Broken!", "Huge!", "NotMine!")), "list is sorted, damaged files flagged, junk ignored: " + names);
        check(s.exists("ALPHA") && s.exists("beta") && !s.exists("zzz"), "exists is case-insensitive");
        try { check(s.load("alpha").language().equals("en"), "load"); } catch (ProfileException e) { check(false, "load failed"); }
        for (String bad : new String[] {"Broken", "NotMine", "Huge", "missing"}) {
            boolean threw = false;
            try { s.load(bad); } catch (ProfileException e) { threw = true; }
            check(threw, "loading '" + bad + "' fails cleanly");
        }
        try { s.load("../x"); check(false, "path traversal"); } catch (ProfileException e) { check(true, "path traversal rejected"); }
        try { s.delete("Broken"); } catch (ProfileException e) { check(false, "delete failed"); }
        check(!s.exists("Broken") && s.list().size() == 4, "delete removes only that file");
        check(Files.notExists(dir.resolve("configs").resolve("alpha.properties.tmp")), "no temp files left behind");
    }

    // ---------------------------------------------------------------- context
    static final PlayerInfo PLAYER = new PlayerInfo() {
        @Override public String name() { return "Steve"; }
        @Override public String gameVersion() { return "1.21.11"; }
    };

    static GuiContext newContext(Path dir) {
        AtomicLong t = new AtomicLong();
        return new GuiContext(dir, path -> GuiSelfTest.class.getResourceAsStream(path), Locale.US, PLAYER, t::get, t::get);
    }

    static void context() throws IOException {
        Path dir = Files.createTempDirectory("blossom-ctx");
        GuiContext c = newContext(dir);
        check(c.menuKey() == 344 && c.config().menuKey() == GuiConfig.DEFAULT_MENU_KEY, "default menu key is Right Shift");
        check(c.visualThemes().current() == VisualTheme.DARK && c.accentThemes().current() == BlossomTheme.THEME && c.language().code().equals("en"), "defaults");
        DemoModules.register(c::registerModule);
        ModuleDescriptor slider = c.modules().find("demo_slider");
        slider.setEnabled(true);
        ((NumberSetting) slider.settings().get(0)).set(5.0);
        ((ModeSetting) c.modules().find("demo_mode").settings().get(0)).next();
        c.modulesChanged();

        check(!c.createConfig("").ok() && !c.createConfig("a/b").ok(), "create rejects bad names");
        GuiContext.Outcome made = c.createConfig("First");
        check(made.ok() && made.messageKey().equals("config.ok.saved") && made.detail().equals("First"), "create");
        check(!c.createConfig("first").ok() && c.createConfig("first").messageKey().equals("config.err.exists"), "create does not overwrite (case-insensitive)");

        // change everything, then load the config and see everything come back
        c.setVisualTheme(VisualTheme.LIQUID_GLASS);
        c.setLanguage("ru");
        c.setMenuKey(70);
        slider.setEnabled(false);
        ((NumberSetting) slider.settings().get(0)).set(1.0);
        ((ModeSetting) c.modules().find("demo_mode").settings().get(0)).next();
        GuiContext.Outcome loaded = c.loadConfig("First");
        check(loaded.ok() && loaded.messageKey().equals("config.ok.loaded"), "load ok: " + loaded);
        check(c.visualThemes().current() == VisualTheme.DARK && c.language().code().equals("en") && c.menuKey() == 344, "load restores visual theme, language, menu key");
        check(slider.enabled() && ((NumberSetting) slider.settings().get(0)).value() == 5.0, "load restores module state and settings");
        check(((ModeSetting) c.modules().find("demo_mode").settings().get(0)).get().equals("sharp"), "load restores mode setting");

        check(c.saveConfigAs("First").ok() && c.listConfigs().size() == 1, "overwrite save");
        check(!c.loadConfig("nope").ok() && c.loadConfig("nope").messageKey().equals("config.err.missing"), "load of a missing config fails cleanly");
        Files.writeString(dir.resolve("blossom").resolve("configs").resolve("Bad.properties"), "format=1\nmenuKey=zz\nmodule.demo_slider.setting.range=oops\nvisualTheme=nonsense\n");
        GuiContext.Outcome partial = c.loadConfig("Bad");
        check(partial.ok() && partial.messageKey().equals("config.ok.loaded_partial"), "partly invalid config loads the valid part: " + partial);
        check(c.visualThemes().current() == VisualTheme.DARK && c.menuKey() == 344, "invalid values leave the current ones");
        check(c.deleteConfig("Bad").ok() && c.deleteConfig("First").ok() && c.listConfigs().isEmpty(), "delete");
        check(c.deleteConfig("First").ok(), "deleting an absent file is not an error");

        // the player source is injected, never invented
        check(c.player().name().equals("Steve") && Initials.of(c.player().name()).equals("S"), "player info");
    }

    static void persistence() throws IOException {
        Path dir = Files.createTempDirectory("blossom-persist");
        GuiContext a = newContext(dir);
        a.setVisualTheme(VisualTheme.LIGHT);
        a.setLanguage("de");
        a.setMenuKey(345);
        a.setLastTab("themes");
        DemoModules.register(a::registerModule);
        a.modules().find("demo_bool").setEnabled(true);
        ((BooleanSetting) a.modules().find("demo_bool").settings().get(0)).set(false);
        a.modulesChanged();
        a.flush();

        GuiContext b = newContext(dir);   // "restart"
        check(b.visualThemes().current() == VisualTheme.LIGHT && b.accentThemes().current().id().equals("blossom"), "themes survive a restart");
        check(b.language().code().equals("de") && b.menuKey() == 345 && b.config().lastTab().equals("themes"), "language, menu key, last tab survive a restart");
        b.registerModule(new Module("demo_bool", "Bool Demo", "", ModuleCategory.COMBAT,
            List.of(new BooleanSetting("only_players", "k", true)), null));
        check(b.modules().find("demo_bool").enabled() && !((BooleanSetting) b.modules().find("demo_bool").settings().get(0)).value(), "module state restored when the module registers");
        b.modulesChanged();
        b.flush();
        GuiContext c2 = newContext(dir);
        c2.registerModule(new Module("demo_slider", "S", "", ModuleCategory.COMBAT, List.of(), null));
        check(!c2.modules().find("demo_slider").enabled(), "modules registered later start from their own defaults");
        c2.modulesChanged();
        c2.flush();
        GuiContext d = newContext(dir);
        d.registerModule(new Module("demo_bool", "Bool Demo", "", ModuleCategory.COMBAT, List.of(new BooleanSetting("only_players", "k", true)), null));
        check(d.modules().find("demo_bool").enabled(), "state of modules not yet registered is kept when saving");

        // damaged GUI config and module state do not break startup
        Files.writeString(dir.resolve("blossom-gui.properties"), "language=\\uZZZZ\n");
        Files.writeString(dir.resolve("blossom").resolve("modules.properties"), "garbage without format\n");
        GuiContext e = newContext(dir);
        check(e.visualThemes().current() == VisualTheme.DARK && e.language().code().equals("en") && e.menuKey() == 344, "damaged GUI config -> defaults");
        e.registerModule(new Module("demo_bool", "Bool Demo", "", ModuleCategory.COMBAT, List.of(), null));
        check(!e.modules().find("demo_bool").enabled(), "damaged module state -> defaults");
        Files.writeString(dir.resolve("blossom-gui.properties"), "visualTheme=bogus\naccentTheme=bogus\nmenuKey=256\nlanguage=xx\n");
        GuiContext f = newContext(dir);
        check(f.visualThemes().current() == VisualTheme.DARK && f.accentThemes().current() == BlossomTheme.THEME && f.menuKey() == 344 && f.language().code().equals("en"), "unknown values -> defaults (Escape is not bindable)");
        check(!f.setMenuKey(256) && !f.setMenuKey(0) && f.setMenuKey(32) && f.menuKey() == 32, "menu key validation");

        // autosave debounce
        Path dir2 = Files.createTempDirectory("blossom-debounce");
        AtomicLong ms = new AtomicLong(1000);
        GuiContext g = new GuiContext(dir2, path -> GuiSelfTest.class.getResourceAsStream(path), Locale.US, PLAYER, ms::get, ms::get);
        DemoModules.register(g::registerModule);
        g.modules().find("demo_plain").setEnabled(true);
        g.modulesChanged();
        g.tickAutosave();
        check(Files.notExists(dir2.resolve("blossom").resolve("modules.properties")), "no write before the debounce delay");
        ms.addAndGet(GuiContext.AUTOSAVE_DELAY_MS + 1);
        g.tickAutosave();
        check(Files.exists(dir2.resolve("blossom").resolve("modules.properties")), "written after the debounce delay");
    }

    // ---------------------------------------------------------------- i18n
    static void i18n() throws IOException {
        check(Localization.resolve("auto", Locale.forLanguageTag("ru-RU")).equals("ru"), "auto + ru system");
        check(Localization.resolve("auto", Locale.GERMANY).equals("de"), "auto + de system");
        check(Localization.resolve("auto", Locale.FRANCE).equals("en"), "auto + unsupported system");
        check(Localization.resolve("de", Locale.US).equals("de") && Localization.resolve("xx", Locale.US).equals("en") && Localization.resolve(null, null).equals("en"), "explicit / unknown / null");

        Localization.ResourceOpener real = path -> GuiSelfTest.class.getResourceAsStream(path);
        Map<String, Properties> files = new java.util.HashMap<>();
        for (String lang : Localization.SUPPORTED) {
            Properties p = new Properties();
            try (var in = real.open("/assets/blossom_render/lang/" + lang + ".properties")) {
                check(in != null, lang + ".properties exists");
                if (in != null) p.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            }
            files.put(lang, p);
        }
        for (String lang : List.of("ru", "de")) {
            check(files.get(lang).stringPropertyNames().equals(files.get("en").stringPropertyNames()), lang + " has exactly the keys of en");
            boolean empty = false, same = false;
            for (String k : files.get(lang).stringPropertyNames()) empty |= files.get(lang).getProperty(k).isBlank();
            check(!empty, lang + " has no empty values");
            int identical = 0;
            for (String k : files.get("en").stringPropertyNames()) if (files.get(lang).getProperty(k).equals(files.get("en").getProperty(k))) identical++;
            int proper = 0;   // proper names (the 17 premium theme names) and the UID label are the same in every language
            for (String k : files.get("en").stringPropertyNames()) if ((k.startsWith("theme.") || k.equals("profile.uid")) && files.get(lang).getProperty(k).equals(files.get("en").getProperty(k))) proper++;
            check(identical - proper < 12, lang + " is really translated (identical to en: " + (identical - proper) + ")");
        }
        // every tab/group/visual theme/accent theme/message key used by code exists
        List<String> needed = new ArrayList<>(List.of("search.placeholder", "search.empty", "modules.empty.title", "modules.empty.subtitle",
            "profile.unknown", "profile.fabric", "settings.menu_bind", "settings.menu_bind.waiting", "settings.visual", "settings.language", "themes.selected",
            "config.name_placeholder", "config.create", "config.save", "config.load", "config.delete", "config.confirm_delete", "config.empty", "config.corrupted"));
        for (TabDefinition t : DefaultTabs.create().allTabs()) needed.add(t.nameKey());
        for (TabGroup g : DefaultTabs.create().groups()) needed.add(g.nameKey());
        for (VisualTheme v : VisualTheme.values()) needed.add(v.nameKey());
        needed.add(BlossomTheme.THEME.nameKey());
        for (String k : needed) check(files.get("en").containsKey(k), "en key present: " + k);

        LocalizationManager m = new LocalizationManager(real, "auto", Locale.US);
        check(m.current().tr("tab.combat").equals("Combat") && m.code().equals("en"), "manager starts in English");
        check(m.set("ru") && m.current().tr("tab.combat").equals("\u0411\u043e\u0439"), "switching to Russian updates labels");
        check(m.set("de") && m.current().tr("tab.settings").equals("Einstellungen"), "switching to German updates labels");
        check(!m.set("de") && !m.set("xx") && !m.set(null) && m.code().equals("de"), "no-op / unsupported switches ignored");
        check(m.current().trOr("Some Module").equals("Some Module") && m.current().trOr("tab.misc").equals("Sonstiges"), "trOr keeps plain text");
        check(m.current().format("config.ok.saved", "X").equals("Gespeichert: X"), "format");
        check(LocalizationManager.LANGUAGES.size() == 3, "three languages offered");
    }

    // ---------------------------------------------------------------- misc
    static void keys() {
        check(KeyNames.name(344).equals("Right Shift") && KeyNames.name(65).equals("A") && KeyNames.name(290).equals("F1") && KeyNames.name(32).equals("Space") && KeyNames.name(9999).equals("Key 9999"), "key names");
        boolean distinct = true;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int k = 32; k <= 348; k++) if (GuiConfig.isBindableKey(k)) distinct &= !KeyNames.name(k).isBlank();
        check(distinct, "every bindable key has a name");
        check(GuiConfig.isBindableKey(344) && !GuiConfig.isBindableKey(256) && !GuiConfig.isBindableKey(-1) && !GuiConfig.isBindableKey(349), "bindable range");

        // KeySetting (Activate Key): default, set/clear, text form, legacy letters, rejects
        KeySetting ks = new KeySetting("activate_key", "Activate Key", 71);
        check(ks.key() == 71 && ks.bound() && ks.get() == 71 && ks.serialize().equals("71"), "key setting default");
        check(ks.set(344) && ks.key() == 344 && !ks.set(256) && ks.key() == 344 && !ks.set(-1) && !ks.set(31) && !ks.set(349) && ks.key() == 344, "key setting accepts bindable keys only (Escape reserved)");
        ks.clear();
        check(!ks.bound() && ks.key() == KeySetting.NONE && ks.serialize().equals("none"), "key setting cleared is 'none', not a real key");
        check(ks.deserialize("none") && !ks.bound() && ks.deserialize("90") && ks.key() == 90 && ks.deserialize(" 71 ") && ks.key() == 71, "key setting text round trip");
        check(ks.deserialize("G") && ks.key() == 71 && ks.deserialize("Z") && ks.key() == 90 && ks.deserialize("A") && ks.key() == 65, "legacy letter configs load (G -> 71)");
        int before = ks.key();
        check(!ks.deserialize("g") && !ks.deserialize("") && !ks.deserialize(null) && !ks.deserialize("256") && !ks.deserialize("-1") && !ks.deserialize("12x") && !ks.deserialize("99999999999") && ks.key() == before, "invalid stored keys are refused and keep the value");
        ks.set(300); ks.reset();
        check(ks.key() == 71, "key setting reset goes back to the default");
        KeySetting unbound = new KeySetting("k", "k", KeySetting.NONE);
        check(!unbound.bound() && unbound.serialize().equals("none"), "key setting may start unbound");
        boolean badDefault = false;
        try { new KeySetting("k", "k", 256); } catch (IllegalArgumentException ex) { badDefault = true; }
        check(badDefault, "key setting with Escape as default rejected");
        check(SettingsMetrics.rowHeight(ks) == SettingsMetrics.KEY_H && SettingsMetrics.panelHeight(List.of(ks)) > 0f, "key setting has a row height");

        KeyEdge e = new KeyEdge();
        check(!e.update(false, true) && e.update(true, true) && !e.update(true, true) && !e.update(false, true) && e.update(true, true), "rising edge opens once per press");
        KeyEdge f = new KeyEdge();
        check(!f.update(true, false) && !f.update(true, true), "a key held down while opening was not allowed does not open later");
        f.update(false, true);
        KeyEdge g = new KeyEdge();
        g.update(true, true);          // opened
        g.suppressUntilRelease();      // closed with the same key while still holding it
        check(!g.update(true, true) && !g.update(false, true) && g.update(true, true), "suppress until release, then works again");
    }

    static void misc() {
        check(Initials.of("steve").equals("S") && Initials.of("_x").equals("X") && Initials.of("").equals("?") && Initials.of(null).equals("?") && Initials.of("\u0432\u0430\u0441\u044f").equals("\u0412"), "initials");
        java.util.function.ToDoubleFunction<String> w = s -> s.length() * 5.0;
        check(TextFit.ellipsize("short", 100, w).equals("short"), "fits -> unchanged");
        String cut = TextFit.ellipsize("a very long module description", 60, w);
        check(cut.endsWith(TextFit.ELLIPSIS) && w.applyAsDouble(cut) <= 60 && cut.length() > 3, "ellipsized to width: '" + cut + "'");
        check(TextFit.ellipsize("abc", 2, w).isEmpty(), "nothing fits -> empty");
        check(TextFit.ellipsize("", 10, w).isEmpty(), "empty text");

        check(ScrollMath.maxOffset(100, 200) == 0 && ScrollMath.maxOffset(300, 200) == 100, "max offset");
        check(ScrollMath.clamp(-5, 300, 200) == 0 && ScrollMath.clamp(500, 300, 200) == 100 && ScrollMath.clamp(40, 300, 200) == 40, "clamp");
        float thumb = ScrollMath.thumbLength(200, 400, 10);
        check(thumb == 100 && ScrollMath.thumbOffset(0, 400, 200, thumb) == 0 && ScrollMath.thumbOffset(200, 400, 200, thumb) == 100, "thumb at both ends");
        check(ScrollMath.thumbLength(200, 100, 10) == 200 && ScrollMath.thumbLength(100, 100000, 12) == 12, "thumb bounds");

        for (float view : new float[] {100f, 188f, 250f}) {
            float ch = ThemeGridLayout.cardHeight(view, ThemeGridLayout.GAP);
            check(Math.abs(ThemeGridLayout.contentHeight(4, ch, ThemeGridLayout.GAP) - view) < 0.001f, "exactly 4 cards fill a viewport of " + view);
            check(ThemeGridLayout.contentHeight(5, ch, ThemeGridLayout.GAP) > view && ThemeGridLayout.contentHeight(1, ch, ThemeGridLayout.GAP) < view && ThemeGridLayout.contentHeight(0, ch, 5) == 0, "5th card scrolls, 1 card does not");
        }
        // two columns: four cards = two rows; no card spans the width; cells never overlap and stay inside the viewport
        check(ThemeGridLayout.COLUMNS == 2 && ThemeGridLayout.VISIBLE == 4, "grid is 2 columns x 2 rows = 4 visible cards");
        check(ThemeGridLayout.rows(0) == 0 && ThemeGridLayout.rows(1) == 1 && ThemeGridLayout.rows(2) == 1 && ThemeGridLayout.rows(3) == 2 && ThemeGridLayout.rows(5) == 3, "rows per card count");
        for (float vw : new float[] {120f, 265f, 400f}) {
            for (float vh : new float[] {90f, 160f, 188f}) {
                float gap = ThemeGridLayout.GAP, cw = ThemeGridLayout.cardWidth(vw, gap, 0f), chh = ThemeGridLayout.cardHeight(vh, gap);
                check(Math.abs(2 * cw + gap - vw) < 0.001f, "two cards plus the gap fill the width " + vw);
                check(cw < vw * 0.5f + 0.001f, "one card never takes more than half the width");
                float cwScroll = ThemeGridLayout.cardWidth(vw, gap, 5f);
                check(Math.abs(2 * cwScroll + gap + 5f - vw) < 0.001f, "scroll bar room is reserved");
                for (int i = 0; i < 8; i++) {
                    float x = ThemeGridLayout.cellX(i, 0f, cw, gap), y = ThemeGridLayout.cellY(i, 0f, chh, gap);
                    check(x >= 0f && x + cw <= vw + 0.001f, "cell " + i + " inside the viewport width");
                    for (int j = i + 1; j < 8; j++) {
                        float x2 = ThemeGridLayout.cellX(j, 0f, cw, gap), y2 = ThemeGridLayout.cellY(j, 0f, chh, gap);
                        boolean overlap = x < x2 + cw && x2 < x + cw && y < y2 + chh && y2 < y + chh;
                        check(!overlap, "cells " + i + " and " + j + " do not overlap");
                    }
                }
                check(Math.abs(ThemeGridLayout.cellY(2, 0f, chh, gap) + chh - vh) < 0.001f, "the second row ends exactly at the viewport bottom");
            }
        }
        check(ThemeGridLayout.cardHeight(-5f, 5f) == 0f && ThemeGridLayout.cardWidth(1f, 5f, 0f) == 0f, "degenerate viewports give zero size, never negative");
    }

    // ---------------------------------------------------------------- appearance / accent tint
    private static int over(int fg, int bg) {   // fg (with alpha) composited on an opaque bg
        float a = Color.a(fg) / 255f;
        return Color.argb(255, Math.round(Color.r(fg) * a + Color.r(bg) * (1 - a)), Math.round(Color.g(fg) * a + Color.g(bg) * (1 - a)),
            Math.round(Color.b(fg) * a + Color.b(bg) * (1 - a)));
    }

    static void appearance() throws IOException {
        // table palette (blossom_accent.xlsx, row "Blossom Accent") is the only accent theme
        int[] table = {0xFF2A1A1E, 0xFF5A2F3E, 0xFFD9739A, 0xFFF2B8C6, 0xFFE8C27A};
        check(java.util.Arrays.equals(BlossomTheme.THEME.palette().asArray(), table), "palette equals the table values");
        check(new ThemeEngine(new VisualThemeManager(VisualTheme.DARK, () -> 0L), new AccentThemeManager(BlossomTheme.THEME, () -> 0L)).accent().all().size() == 1, "only one accent theme");

        // limits, snapping, NaN
        Appearance a = new Appearance();
        check(a.animationSpeed() == 1.0f && a.panelOpacity() == 1.0f && a.cornerRadius() == 1.3f, "appearance defaults");
        a.setAnimationSpeed(9f); check(a.animationSpeed() == 2.0f, "speed clamps high");
        a.setAnimationSpeed(-3f); check(a.animationSpeed() == 0.0f, "speed clamps low to 0 (animations off)");
        a.setAnimationSpeed(1.234f); check(a.animationSpeed() == 1.23f, "speed snaps to 0.01: " + a.animationSpeed());
        a.setPanelOpacity(0.1f); check(a.panelOpacity() == 0.4f, "opacity floor 40%");
        a.setPanelOpacity(7f); check(a.panelOpacity() == 1.0f, "opacity cap 100%");
        a.setCornerRadius(-1f); check(a.cornerRadius() == 0f, "radius floor");
        int rev = a.revision();
        check(!a.setCornerRadius(0f) && a.revision() == rev, "no change, no revision bump");
        a.setCornerRadius(Float.NaN); check(a.cornerRadius() == Appearance.CORNER_DEFAULT, "NaN -> default");

        // persisted in the GUI config and restored
        Path dir = Files.createTempDirectory("app");
        GuiConfig cfg = GuiConfig.load(dir.resolve("g.properties"));
        check(cfg.appearance().animationSpeed() == 1.0f && cfg.appearance().cornerRadius() == 1.3f, "missing file -> defaults");
        cfg.appearance().setAnimationSpeed(1.5f); cfg.appearance().setPanelOpacity(0.65f); cfg.appearance().setCornerRadius(0.85f);
        cfg.save();
        GuiConfig back = GuiConfig.load(dir.resolve("g.properties"));
        check(back.appearance().animationSpeed() == 1.5f && back.appearance().panelOpacity() == 0.65f && back.appearance().cornerRadius() == 0.85f, "appearance round-trips");

        // the opacity touches surfaces only; text, accent and knobs are unchanged
        for (VisualTheme v : VisualTheme.values()) {
            AccentPalette p = BlossomTheme.THEME.palette();
            VisualSurface tinted = SurfaceTint.apply(v.surface(), p);
            Theme full = new ResolvedTheme(tinted, p, 1f, 1f, 1f), faded = new ResolvedTheme(tinted, p, 0.4f, 1f, 1f);
            check(Color.a(faded.windowFlat()) <= Color.a(full.windowFlat()) && Color.a(faded.glassTint()) < Color.a(full.glassTint())
                && Color.a(faded.sidebarSurface()) < Color.a(full.sidebarSurface()) && Color.a(faded.card()) < Color.a(full.card()), v + ": surfaces fade");
            check(faded.textPrimary() == full.textPrimary() && faded.textSecondary() == full.textSecondary() && faded.accent() == full.accent()
                && faded.toggleOffTrack() == full.toggleOffTrack() && faded.knobOn() == full.knobOn() && faded.divider() == full.divider(), v + ": text/accent/toggle untouched");
            check(Math.abs(new ResolvedTheme(tinted, p, 1f, 1.5f, 1f).radiusScale() - tinted.radiusScale() * 1.5f) < 1e-6 && new ResolvedTheme(tinted, p, 1f, 0f, 1f).radiusScale() == 0f, v + ": corner scale multiplies the theme roundness");
            check(new ResolvedTheme(tinted, p, 1f, 1f, 2f).animationSpeed() == 2f && new ResolvedTheme(tinted, p).animationSpeed() == 1f, v + ": animation speed carried");

            // readability on the tinted surfaces (opacity 100%)
            int base = tinted.base();
            for (int surf : new int[] {base, over(full.card(), base), over(full.cardHover(), base), over(full.sidebarSurface(), base), over(full.fieldFill(), base)}) {
                String tag = v + " on #" + Integer.toHexString(surf & 0xFFFFFF);
                check(Contrast.ratio(Color.withAlpha(full.textPrimary(), 255), surf) >= 7.0, tag + " primary text " + Contrast.ratio(full.textPrimary(), surf));
                check(Contrast.ratio(over(full.textSecondary(), surf), surf) >= 4.5, tag + " secondary text " + Contrast.ratio(over(full.textSecondary(), surf), surf));
                check(Contrast.ratio(full.accentText(), surf) >= 4.5 - 0.6, tag + " accent text " + Contrast.ratio(full.accentText(), surf));
            }
        }
        // dark and glass carry the dark accent; light stays light
        AccentPalette bp = BlossomTheme.THEME.palette();
        check(SurfaceTint.apply(VisualTheme.DARK.surface(), bp).windowFlat() == Color.withAlpha(bp.background(), Color.a(VisualTheme.DARK.surface().windowFlat())), "Dark window = Background Accent");
        check(Color.r(SurfaceTint.apply(VisualTheme.LIQUID_GLASS.surface(), bp).glassTint()) == Color.r(bp.background()), "Liquid Glass tint = Background Accent");
        check(Contrast.luminance(SurfaceTint.apply(VisualTheme.LIGHT.surface(), bp).base()) > 0.7, "Light stays light");

        // theme engine: cached at rest, new when the appearance changes, accent/visual switch keeps the values
        AtomicLong clock = new AtomicLong(1L);
        Appearance ap = new Appearance();
        ThemeEngine eng = ThemeEngine.create(VisualTheme.DARK, "blossom", clock::get, ap);
        Theme t1 = eng.resolve();
        check(eng.resolve() == t1, "resolved theme is reused while nothing changes");
        ap.setPanelOpacity(0.5f);
        check(eng.resolve() != t1 && Color.a(eng.resolve().card()) < Color.a(t1.card()), "opacity change is picked up at once");
        eng.visual().set(VisualTheme.LIGHT);
        check(ap.panelOpacity() == 0.5f, "visual switch does not touch appearance");
        VisualThemeManager fast = new VisualThemeManager(VisualTheme.DARK, clock::get, ap);
        ap.setAnimationSpeed(2.0f);
        fast.set(VisualTheme.LIGHT);
        clock.addAndGet(VisualThemeManager.TRANSITION_NANOS / 2 + 10);
        check(!fast.transitioning(), "theme transition shortened by animation speed");
    }

    // ---------------------------------------------------------------- stage 2: speed 0..2, typed values, themes, uid, profile appearance
    static void stage2() throws Exception {
        // animation speed 0..2 in steps of 0.01, every step reachable
        Appearance a = new Appearance();
        check(Appearance.SPEED_MIN == 0f && Appearance.SPEED_MAX == 2f && Appearance.SPEED_STEP == 0.01f, "speed range 0..2, step 0.01");
        a.setAnimationSpeed(1.32f); check(a.animationSpeed() == 1.32f, "1.32 is selectable: " + a.animationSpeed());
        boolean allSteps = true;
        for (int k = 0; k <= 200; k++) { a.setAnimationSpeed(k / 100f); allSteps &= Math.abs(a.animationSpeed() - k / 100f) < 1e-6f; }
        check(allSteps, "all 201 speed steps 0.00..2.00 are reachable");
        boolean allPct = true;
        for (int k = 40; k <= 100; k++) { a.setPanelOpacity(k / 100f); allPct &= Math.abs(a.panelOpacity() - k / 100f) < 1e-6f; }
        for (int k = 0; k <= 200; k++) { a.setCornerRadius(k / 100f); allPct &= Math.abs(a.cornerRadius() - k / 100f) < 1e-6f; }
        check(allPct, "every 1 % of panel opacity (40..100) and corner radius (0..200) is reachable");
        check(Appearance.scaleMs(200f, 0f) == 0f && Appearance.scaleMs(200f, 2f) == 100f && Appearance.scaleMs(200f, 0.5f) == 400f && Appearance.scaleMs(200f, Float.NaN) == 0f, "scaleMs: 0 = off, 2x halves, 0.5x doubles");
        check(Appearance.scaleNanos(280_000_000L, 0f) == 0L && Appearance.scaleNanos(280_000_000L, 2f) == 140_000_000L, "scaleNanos");
        check(new ResolvedTheme(SurfaceTint.apply(VisualTheme.DARK.surface(), BlossomTheme.THEME.palette()), BlossomTheme.THEME.palette(), 1f, 1f, 0f).animationSpeed() == 0f, "ResolvedTheme keeps speed 0");
        AtomicLong clock = new AtomicLong(1L);
        Appearance off = new Appearance(); off.setAnimationSpeed(0f);
        VisualThemeManager vm = new VisualThemeManager(VisualTheme.DARK, clock::get, off);
        vm.set(VisualTheme.LIGHT);
        check(!vm.transitioning() && vm.surface() == VisualTheme.LIGHT.surface(), "speed 0: Visual Theme switches instantly");

        // typed numbers
        check(dev.blossom.client.gui.layout.NumberText.parse("1.32").getAsDouble() == 1.32 && dev.blossom.client.gui.layout.NumberText.parse("1,32").getAsDouble() == 1.32, "'1.32' and '1,32' parse the same");
        check(dev.blossom.client.gui.layout.NumberText.parse(" 67% ").getAsDouble() == 67.0 && dev.blossom.client.gui.layout.NumberText.parse("1.5x").getAsDouble() == 1.5, "trailing % and x are ignored");
        check(dev.blossom.client.gui.layout.NumberText.parse(".5").getAsDouble() == 0.5 && dev.blossom.client.gui.layout.NumberText.parse("2.").getAsDouble() == 2.0 && dev.blossom.client.gui.layout.NumberText.parse("-3").getAsDouble() == -3.0, ".5, 2. and -3 parse");
        for (String bad : new String[] {"", " ", "abc", "1.2.3", "1,2,3", "--1", "1e5", "NaN", "Infinity", "%", "x", "1 2", "0x10", null}) {
            check(dev.blossom.client.gui.layout.NumberText.parse(bad).isEmpty(), "rejected: " + bad);
        }
        NumberSetting ns = new NumberSetting("range", "r", 3.0, 1.0, 6.0, 0.5);
        ns.set(dev.blossom.client.gui.layout.NumberText.parse("4,3").getAsDouble());
        check(ns.value() == 4.5, "a typed module value snaps to the step: " + ns.value());

        // the 18 premium themes (17 rows from premium_themes.xlsx plus Midnight Noel)
        List<AccentTheme> prem = dev.blossom.client.gui.theme.PremiumThemes.ALL;
        check(prem.size() == 18, "18 premium themes");
        java.util.Set<String> ids = new java.util.HashSet<>();
        ids.add(BlossomTheme.THEME.id());
        Properties en = new Properties(), ru = new Properties(), de = new Properties();
        for (var e : Map.of("en", en, "ru", ru, "de", de).entrySet()) {
            try (var in = GuiSelfTest.class.getResourceAsStream("/assets/blossom_render/lang/" + e.getKey() + ".properties")) {
                e.getValue().load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        for (AccentTheme t : prem) {
            check(ids.add(t.id()), t.id() + ": unique id");
            AccentPalette p = t.palette();
            double[] lum = new double[5];
            int[] cols = p.asArray();
            for (int i = 0; i < 5; i++) { lum[i] = Contrast.luminance(cols[i]); check(Color.a(cols[i]) == 255, t.id() + ": opaque color " + i); }
            check(lum[0] < lum[1] && lum[1] < lum[2] && lum[2] < lum[3] && lum[3] < lum[4], t.id() + ": palette runs dark to light (Background .. Highlight)");
            check(en.containsKey(t.nameKey()) && ru.containsKey(t.nameKey()) && de.containsKey(t.nameKey()), t.id() + ": name in en/ru/de");
            // the menu stays readable with this theme in every Visual Theme
            for (VisualTheme v : VisualTheme.values()) {
                VisualSurface tinted = SurfaceTint.apply(v.surface(), p);
                Theme th = new ResolvedTheme(tinted, p);
                check(Contrast.ratio(Color.withAlpha(th.textPrimary(), 255), tinted.base()) >= 7.0, t.id() + " " + v + ": primary text readable (" + String.format(Locale.ROOT, "%.1f", Contrast.ratio(Color.withAlpha(th.textPrimary(), 255), tinted.base())) + ")");
                check(Contrast.ratio(th.accentText(), tinted.base()) >= 3.9, t.id() + " " + v + ": accent text readable");
            }
        }
        ThemeEngine eng = ThemeEngine.create(VisualTheme.DARK, "deep-sapphire", clock::get, new Appearance());
        check(eng.accent().all().size() == 19 && eng.accent().all().get(0) == BlossomTheme.THEME, "Blossom + 18, Blossom first");
        check(eng.accent().current().id().equals("deep-sapphire") && eng.accent().palette() == eng.accent().current().palette(), "saved accent theme is selected at startup without a fade");
        check(ThemeEngine.create(VisualTheme.DARK, "no-such-theme", clock::get, new Appearance()).accent().current() == BlossomTheme.THEME, "unknown saved theme -> Blossom");

        // appearance in named configs
        Path dir = Files.createTempDirectory("blossom-s2");
        GuiContext c = newContext(dir);
        c.setPanelOpacity(0.55f); c.setCornerRadius(0.8f); c.setAnimationSpeed(1.5f);
        check(c.createConfig("Look").ok(), "config with appearance created");
        Properties stored = new Properties();
        try (var r = Files.newBufferedReader(dir.resolve("blossom").resolve("configs").resolve("Look.properties"))) { stored.load(r); }
        check("0.55".equals(stored.getProperty("panelOpacity")) && "0.8".equals(stored.getProperty("cornerRadius")), "config file holds panelOpacity and cornerRadius: " + stored.getProperty("panelOpacity") + " " + stored.getProperty("cornerRadius"));
        c.setPanelOpacity(0.9f); c.setCornerRadius(1.7f); c.setAnimationSpeed(0.3f);
        GuiContext.Outcome o = c.loadConfig("Look");
        check(o.ok() && o.messageKey().equals("config.ok.loaded"), "load ok: " + o);
        check(c.appearance().panelOpacity() == 0.55f && c.appearance().cornerRadius() == 0.8f, "loading restores panel opacity and corner radius");
        check(c.appearance().animationSpeed() == 0.3f, "animation speed is not part of a config (left as it was)");
        Files.writeString(dir.resolve("blossom").resolve("configs").resolve("Old.properties"), "format=1\n");
        check(c.loadConfig("Old").ok() && c.appearance().panelOpacity() == 0.55f && c.appearance().cornerRadius() == 0.8f, "an older config without the keys leaves the values alone");
        Files.writeString(dir.resolve("blossom").resolve("configs").resolve("Wild.properties"), "format=1\npanelOpacity=9\ncornerRadius=-3\n");
        check(c.loadConfig("Wild").ok() && c.appearance().panelOpacity() == 1.0f && c.appearance().cornerRadius() == 0.0f, "out-of-range stored values are clamped");
        Files.writeString(dir.resolve("blossom").resolve("configs").resolve("Junk.properties"), "format=1\npanelOpacity=abc\ncornerRadius=NaN\n");
        GuiContext.Outcome junk = c.loadConfig("Junk");
        check(junk.ok() && junk.messageKey().equals("config.ok.loaded_partial") && c.appearance().panelOpacity() == 1.0f, "garbage values are skipped and reported: " + junk);
        ProfileData rt = ProfileCodec.decode(ProfileCodec.encode(new ProfileData("dark", "blossom", "en", 344, "combat", Map.of(), Map.of(), 0, 0.5f, 1.25f)));
        check(rt.panelOpacity() == 0.5f && rt.cornerRadius() == 1.25f, "codec round trip of the appearance values");

        // .uid
        Path udir = Files.createTempDirectory("blossom-uid");
        GuiContext u = newContext(udir);
        check(u.uid() == GuiConfig.UID_UNSET, "UID is unset by default");
        UidCommand.Result r = UidCommand.handle(".uid 123", u);
        check(r.handled() && u.uid() == 123 && r.message().contains("123"), "'.uid 123' sets 123: " + r);
        r = UidCommand.handle(".UID 4567", u);
        check(r.handled() && u.uid() == 4567, "upper case works");
        r = UidCommand.handle("  .uid   77  ", u);
        check(r.handled() && u.uid() == 77, "surrounding spaces are fine");
        r = UidCommand.handle(".uid", u);
        check(r.handled() && r.message().contains("77") && u.uid() == 77, "'.uid' reports the current value: " + r.message());
        for (String bad : new String[] {".uid abc", ".uid 12a", ".uid -5", ".uid 1234567890", ".uid 1 2", ".uid 1.5"}) {
            int before = u.uid();
            r = UidCommand.handle(bad, u);
            check(r.handled() && u.uid() == before, "rejected, UID unchanged: " + bad);
        }
        for (String other : new String[] {"hello", "uid 5", ".uidx 5", "x .uid 5", "/uid 5", "", ".", ".ui 5"}) {
            r = UidCommand.handle(other, u);
            check(!r.handled(), "not a UID command: '" + other + "'");
        }
        check(!UidCommand.handle(null, u).handled(), "null is ignored");
        r = UidCommand.handle(".uid 0", u);
        check(u.uid() == 0 && r.handled(), "0 is a real value, distinct from unset");
        u.setUid(4567);
        GuiContext u2 = newContext(udir);
        check(u2.uid() == 4567, "UID survives a restart: " + u2.uid());
        check(!u2.setUid(-1) && !u2.setUid(1_000_000_000) && u2.uid() == 4567, "invalid UIDs are refused");
        u2.setLanguage("ru");
        check(UidCommand.handle(".uid 9", u2).message().contains("установлен"), "messages follow the language");
    }

}
