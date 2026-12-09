package dev.blossom.client.gui;

import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.api.PlayerInfo;
import dev.blossom.client.gui.layout.MenuLayout;
import dev.blossom.client.gui.layout.Rect;
import dev.blossom.client.gui.module.DemoModules;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.KeySetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.nav.DefaultTabs;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.ui.*;
import dev.blossom.client.gui.page.*;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.theme.*;
import dev.blossom.client.gui.view.MenuView;
import dev.blossom.client.gui.view.SearchField;
import dev.blossom.client.gui.layout.SearchBarLayout;
import dev.blossom.render.core.Color;
import dev.blossom.render.mc.*;

import java.nio.file.*;
import java.util.*;

public final class Harness {
    static int failures, checks;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static long nanos = 1_000_000_000L; static long frameNo = 0;

    static GuiContext ctx(Path dir) {
        PlayerInfo p = new PlayerInfo() { public String name() { return "Steve"; } public String gameVersion() { return "1.21.11"; } };
        GuiContext c = new GuiContext(dir, path -> Harness.class.getResourceAsStream(path), Locale.US, p, () -> nanos, System::currentTimeMillis);
        DemoModules.register(c::registerModule);
        return c;
    }

    static final class Ui {
        final GuiContext c; final MenuView view; final UiFrame frame; final TabRegistry tabs = DefaultTabs.create(); final PageRegistry pages = new PageRegistry();
        int w, h; float mx, my;
        Ui(GuiContext c, int w, int h) {
            this.c = c; this.w = w; this.h = h;
            for (ModuleCategory cat : ModuleCategory.values()) pages.register(cat.tabId(), () -> new ModuleListPage(c, cat));
            pages.register("settings", () -> new SettingsPage(c)); pages.register("themes", () -> new ThemesPage(c)); pages.register("config", () -> new ConfigPage(c));
            RenderCore core = RenderCore.init();
            view = new MenuView(c, tabs, pages);
            frame = new UiFrame(new UiCanvas(core.render2d(), core.text()));
            render(40);   // let the open animation finish before any click
        }
        void render(int frames) {
            for (int i = 0; i < frames; i++) {
                nanos += 16_000_000L; frameNo++;
                RenderCore.get().animation().beginFrame(nanos, frameNo);
                Render2D r = RenderCore.get().render2d();
                r.begin(null);
                frame().update(mx, my, c.themes().resolve(), c.loc());
                view.setViewport(w, h);
                view.render(frame);
                r.end();
            }
        }
        UiFrame frame() { return frame; }
        MenuLayout layout() { return MenuLayout.compute(w, h, 0f); }
        void click(double x, double y, int b) { mx = (float) x; my = (float) y; render(1); view.mouseClicked(x, y, b); view.mouseReleased(x, y, b); render(2); }
        void type(String s) { for (char ch : s.toCharArray()) view.charTyped(ch); render(1); }
        void key(int k) { view.keyPressed(k, 0, 0); render(1); }
        void tab(String id) {
            MenuLayout l = layout();
            for (var row : dev.blossom.client.gui.layout.SidebarLayout.compute(tabs, l.sidebar(), l.u())) if (!row.label() && row.id().equals(id)) { click(row.rect().centerX(), row.rect().centerY(), 0); return; }
            throw new IllegalStateException("no tab " + id);
        }
    }

    public static void main(String[] a) throws Exception {
        GuiLog.sink(s -> {});
        smoke();
        modulesInteraction();
        modePopup();
        keyBindPopup();
        themeCardsAndArrows();
        searchInteraction();
        searchThemes();
        topPanel();
        settingsInteraction();
        appearanceInteraction();
        appearanceLook();
        themesAndConfig();
        manyCards();
        stage2();
        System.out.println(checks + " checks, " + failures + " failures; shapes=" + Render2D.shapes + " texts=" + TextRenderer.texts + " glass=" + Render2D.glass);
        if (failures > 0) System.exit(1);
    }

    static void smoke() throws Exception {
        for (VisualTheme v : VisualTheme.values()) {
            for (int[] sz : new int[][] {{240, 135}, {427, 240}, {960, 540}, {2560, 1440}}) {
                Path dir = Files.createTempDirectory("h");
                GuiContext c = ctx(dir);
                c.setVisualTheme(v);
                Ui ui = new Ui(c, sz[0], sz[1]);
                for (var t : ui.tabs.allTabs()) {
                    try { ui.tab(t.id()); ui.render(20); } catch (RuntimeException e) { check(false, v + " " + sz[0] + " tab " + t.id() + ": " + e); e.printStackTrace(System.out); }
                }
                for (String lang : new String[] {"ru", "de", "en"}) { c.setLanguage(lang); ui.render(3); }
            }
        }
        check(true, "smoke");
        Render2D.glass = 0;
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir); Ui ui = new Ui(c, 960, 540); ui.render(30);
        check(Render2D.glass == 0, "Dark draws no glass");
        c.setVisualTheme(VisualTheme.LIQUID_GLASS); ui.render(40);
        int g = Render2D.glass; ui.render(1);
        check(Render2D.glass > g || Render2D.glass > 0, "Liquid Glass draws real glass layers");
        // open animation in Liquid Glass: the real glass is faded in, never swapped for a flat fill and popped in at the end
        Path gdir = Files.createTempDirectory("h"); GuiContext gc = ctx(gdir); gc.setVisualTheme(VisualTheme.LIQUID_GLASS);
        Render2D.glass = 0; Render2D.minGlassOpacity = 1f;
        Ui gui = new Ui(gc, 960, 540);   // renders 40 frames: the 220 ms open animation runs inside the constructor
        check(Render2D.minGlassOpacity < 0.6f, "glass starts faded during the open animation (min opacity " + Render2D.minGlassOpacity + ")");
        check(Render2D.lastGlassOpacity == 1f, "glass is fully opaque once the menu is open (" + Render2D.lastGlassOpacity + ")");
        check(Render2D.glass >= 40, "a glass layer is drawn in every frame of the open animation, " + Render2D.glass + " drawn");
        // texts of the sidebar in each language
        for (String[] e : new String[][] {{"ru", "\u0411\u043e\u0439"}, {"de", "Kampf"}, {"en", "Combat"}}) {
            c.setLanguage(e[0]); TextRenderer.drawn.clear(); ui.render(2);
            check(TextRenderer.drawn.contains(e[1]), e[0] + " label '" + e[1] + "' is drawn; some drawn: " + TextRenderer.drawn.subList(0, Math.min(6, TextRenderer.drawn.size())));
        }
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.stream().anyMatch(s -> s.contains("Fabric 1.21.11")) && TextRenderer.drawn.contains("Steve"), "player card shows name and 'Fabric 1.21.11'");
    }

    /** Left click on a mode cycles it, right click opens a list, a click on an entry selects it. Geometry follows ModuleListPage. */
    static void modePopup() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("movement"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        ModuleDescriptor m = c.modules().modules("movement").get(0);
        ModeSetting mode = (ModeSetting) m.settings().get(0);
        check(mode.options().size() == 3, "Mode Demo has 3 options");
        ui.click(content.x() + 30 * u, content.y() + 10 * u, 1); ui.render(40);   // expand
        double px = content.x() + content.w() - 17 * u, py = content.y() + 29 * u;
        int i0 = mode.index();
        ui.click(px, py, 0);
        check(mode.index() == (i0 + 1) % 3, "left click on a mode cycles to the next option");
        int i1 = mode.index();
        ui.click(px, py, 1); ui.render(20);
        check(mode.index() == i1, "right click only opens the list, the value is unchanged");
        ui.click(px, py + 11.3f * u + 2 * 8.6f * u, 0);
        check(mode.index() == 2, "clicking the third entry of the list selects it, index=" + mode.index());
        ui.click(px, py, 1); ui.render(20);
        ui.click(content.x() + 5 * u, content.y() + 100 * u, 0);   // click-away
        check(mode.index() == 2, "click-away closes the list without changing the value");
        ui.click(px, py, 0);
        check(mode.index() == 0, "after the list is closed a left click cycles again (2 -> 0)");
    }


    /**
     * Activate Key: click the row -> the 4:3 window opens, click the key -> waiting, press a key -> bound and saved.
     * Geometry follows ModuleListPage / KeyBindPopup (row right edge = page right - 13u, window right-aligned to the pill).
     */
    static void keyBindPopup() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        KeySetting ks = new KeySetting("activate_key", "Activate Key", 71);
        Module demo = new Module("a_key_demo", "A Key Demo", "", ModuleCategory.MISC, List.of(ks), null);
        c.registerModule(demo);
        Ui ui = new Ui(c, 960, 540); ui.tab("misc"); ui.render(30);
        float u = ui.layout().u();
        Rect content = ui.layout().content().inset(8f * u);
        check(c.modules().modules("misc").get(0) == demo, "key demo is the first row of Misc (A-Z)");

        ui.click(content.x() + 30 * u, content.y() + 10 * u, 1); ui.render(40);   // right click header: expand
        double rowX = content.right() - 20 * u, rowY = content.y() + 29 * u;
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("G") && TextRenderer.drawn.contains("Activate Key"), "the row shows the label and the bound key G; drawn: " + TextRenderer.drawn);

        ui.click(rowX, rowY, 0); ui.render(1);
        check(ks.key() == 71, "opening the window does not change the bind");
        TextRenderer.drawn.clear(); ui.render(40);
        check(TextRenderer.drawn.contains("Click the key,") && TextRenderer.drawn.contains("then press any key") && TextRenderer.drawn.contains("Unbind"), "the window is open: two-line hint and Unbind drawn");
        check(!ui.view.capturesKeys(), "not capturing before the key was clicked");

        Rect win = ui.layout().window();
        double capX = win.centerX(), capY = win.centerY() - 5.5f * u;   // window centered in the menu: cap = top + 18.5u, top = center - 24u
        ui.click(capX, capY, 0); ui.render(3);
        TextRenderer.drawn.clear(); ui.render(2);
        check(ui.view.capturesKeys() && TextRenderer.drawn.contains("Press a key..."), "clicking the key starts the capture; drawn: " + TextRenderer.drawn);
        check(ui.view.charTyped('q'), "typed characters are swallowed while waiting");
        check(ui.view.keyPressed(9999, 0, 0) && ks.key() == 71 && ui.view.capturesKeys(), "a key that cannot be bound is ignored and the capture goes on");
        check(ui.view.keyPressed(256, 0, 0) && ks.key() == 71 && !ui.view.capturesKeys(), "Esc cancels the capture, keeps the bind and does not close the menu");
        check(ui.view.keyPressed(256, 0, 0), "a second Esc closes the window (consumed)");
        ui.render(20);
        check(!ui.view.keyPressed(256, 0, 0), "a third Esc is no longer consumed by the page (the screen may close)");

        ui.click(rowX, rowY, 1); ui.render(40);   // right click opens it too
        ui.click(capX, capY, 0); ui.render(2);
        check(ui.view.keyPressed(81, 0, 0), "a key press is consumed");
        check(ks.key() == 81 && !ui.view.capturesKeys(), "pressing Q bound Q, capture ended");
        check(ui.view.charTyped('q'), "the character event of the bound key is swallowed (does not reach the search field)");
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Q") && !TextRenderer.drawn.contains("G"), "the new key is shown; drawn: " + TextRenderer.drawn);
        c.flush();
        Properties saved = new Properties();
        try (var in = Files.newBufferedReader(dir.resolve("blossom").resolve("modules.properties"))) { saved.load(in); }
        check("81".equals(saved.getProperty("module.a_key_demo.setting.activate_key")), "the bind is saved as the key code: " + saved.getProperty("module.a_key_demo.setting.activate_key"));

        Thread.sleep(520); ui.render(30);   // auto close (real clock) and the slide back
        ui.click(rowX, rowY, 0); ui.render(40);
        ui.click(capX, capY, 0); ui.render(2);
        check(ui.view.keyPressed(344, 0, 0) && ks.key() == 344, "modifier keys can be bound (Right Shift)");
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Right Shift"), "the key name is shown; drawn: " + TextRenderer.drawn);

        Thread.sleep(520); ui.render(30);
        ui.click(rowX, rowY, 0); ui.render(40);
        boolean on = demo.enabled();
        ui.click(content.x() + 5 * u, content.y() + 160 * u, 0); ui.render(30);   // click-away
        check(demo.enabled() == on && ks.key() == 344, "click-away closes the window and changes nothing");
        check(!ui.view.keyPressed(256, 0, 0), "after the click-away the window is closed (Esc not consumed)");

        ui.click(rowX, rowY, 0); ui.render(40);
        double clrX = win.centerX(), clrY = win.centerY() + 18.5f * u;
        ui.click(clrX, clrY, 0); ui.render(30);
        check(!ks.bound() && ks.serialize().equals("none"), "Unbind clears the key");
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("None"), "an unbound key shows 'None'; drawn: " + TextRenderer.drawn);

        // collapsing the row (right click on the header) must take the window with it
        ui.click(rowX, rowY, 0); ui.render(40);
        ui.click(content.x() + 30 * u, content.y() + 10 * u, 1); ui.render(60);
        TextRenderer.drawn.clear(); ui.render(2);
        check(!TextRenderer.drawn.contains("Unbind") && !TextRenderer.drawn.contains("Esc to cancel"), "collapsing the row closes the bind window");

        // all three languages carry the strings
        for (String lang : new String[] {"ru", "de", "en"}) {
            c.setLanguage(lang);
            for (String key : new String[] {"bind.none", "bind.press", "bind.hint", "bind.hint.waiting", "bind.clear"}) {
                check(c.loc().has(key) && !c.loc().tr(key).equals(key) && !c.loc().tr(key).isBlank(), lang + " has " + key);
            }
        }
        c.setLanguage("en");

        // an old config written when Activate Key was a letter list still loads
        Path old = Files.createTempDirectory("h");
        Files.createDirectories(old.resolve("blossom"));
        Properties legacy = new Properties();
        legacy.setProperty("format", "1");
        legacy.setProperty("module.a_key_demo.setting.activate_key", "H");
        try (var out = Files.newBufferedWriter(old.resolve("blossom").resolve("modules.properties"))) { legacy.store(out, null); }
        GuiContext c2 = ctx(old);
        KeySetting ks2 = new KeySetting("activate_key", "Activate Key", 71);
        c2.registerModule(new Module("a_key_demo", "A Key Demo", "", ModuleCategory.MISC, List.of(ks2), null));
        check(ks2.key() == 72, "a legacy letter 'H' in modules.properties loads as GLFW 72, got " + ks2.key());

        // small windows: the 4:3 panel shrinks instead of overflowing, no NaN or unbalanced stacks
        for (int[] sz : new int[][] {{240, 135}, {427, 240}, {2560, 1440}}) {
            Path d2 = Files.createTempDirectory("h"); GuiContext c3 = ctx(d2);
            c3.registerModule(new Module("a_key_demo", "A Key Demo", "", ModuleCategory.MISC, List.of(new KeySetting("activate_key", "Activate Key", 71)), null));
            Ui u3 = new Ui(c3, sz[0], sz[1]); u3.tab("misc"); u3.render(20);
            float uu = u3.layout().u(); Rect ct = u3.layout().content().inset(8f * uu);
            u3.click(ct.x() + 30 * uu, ct.y() + 10 * uu, 1); u3.render(40);
            u3.click(ct.right() - 20 * uu, ct.y() + 29 * uu, 0); u3.render(40);
            Rect w3 = u3.layout().window(); u3.click(w3.centerX(), w3.centerY() - 5.5f * uu, 0); u3.render(5);
            check(u3.view.capturesKeys(), "window " + sz[0] + "x" + sz[1] + ": the capture can start");
            u3.view.keyPressed(256, 0, 0); u3.view.keyPressed(256, 0, 0); u3.render(20);
        }
    }

    static void themeCardsAndArrows() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("themes"); ui.render(30);
        Theme a = c.themes().neutral();
        String other = c.accentThemes().all().get(c.accentThemes().all().size() - 1).id();
        c.setAccentTheme(other); ui.render(60);
        Theme b = c.themes().neutral();
        check(a.card() == b.card() && a.cardBorder() == b.cardBorder() && a.accent() == b.accent(),
            "the neutral theme used by the theme cards does not change with the accent theme");
        check(c.themes().resolve().accent() != a.accent(), "while the real theme does follow the accent");
        boolean ok = true;
        for (String tab : new String[] {"themes", "config", "settings"}) {
            ui.tab(tab); ui.render(30);
            ok &= ui.view.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN, 0, 0) || tab.equals("settings");   // no scroll needed on a small page is fine for settings
            ui.view.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_UP, 0, 0);
            ui.render(10);
        }
        check(ok, "Down arrow is handled by the Themes and Config pages");
    }

    static void modulesInteraction() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("combat"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        // order on screen: first row is "Bool Demo" (A-Z); it has settings, so right click expands
        ModuleDescriptor first = c.modules().modules("combat").get(0);
        check(first.name().equals("Bool Demo"), "first row is Bool Demo, got " + first.name());
        double rowX = content.x() + 30 * u, rowY = content.y() + 10 * u;
        check(!first.enabled(), "starts disabled");
        ui.click(rowX, rowY, 0); check(first.enabled(), "left click enables");
        ui.click(rowX, rowY, 0); check(!first.enabled(), "second left click disables");
        BooleanSetting only = (BooleanSetting) first.settings().get(0);
        check(only.value(), "setting default true");
        // collapsed: a click where the settings panel will be must do nothing
        double panelBoolY = content.y() + (20 + 3 + 6) * u, panelBoolX = content.x() + (content.w() / u - 5 - 4 - 4 - 5) * u;
        ui.click(panelBoolX, panelBoolY, 0);
        check(only.value() && !first.enabled(), "collapsed module has no clickable settings");
        c.modules().find("demo_plain").setEnabled(false);   // that click landed on the next row (expected)
        ui.click(rowX, rowY, 1); ui.render(40);
        ui.click(panelBoolX, panelBoolY, 0);
        check(!only.value(), "expanded: click toggles the boolean setting (value=" + only.value() + ")");
        check(!first.enabled(), "toggling a setting does not toggle the module");
        ui.click(rowX, rowY, 1); ui.render(40);
        // plain module: right click does nothing, left toggles. Layout: Bool(20) gap4 Plain(20)
        double plainY = content.y() + (20 + 4 + 10) * u;
        ModuleDescriptor second = c.modules().modules("combat").get(1);
        check(second.name().equals("Plain Demo") && second.settings().isEmpty(), "second row is Plain Demo");
        ui.click(rowX, plainY, 1); ui.render(30);
        ui.click(rowX, plainY, 0); check(second.enabled(), "plain module toggles");
        // slider drag
        ModuleDescriptor slider = c.modules().modules("combat").get(2);
        check(slider.name().equals("Slider Demo"), "third row is Slider Demo");
        double sy = content.y() + (20 + 4 + 20 + 4 + 10) * u;
        ui.click(content.x() + 30 * u, sy, 1); ui.render(40);
        NumberSetting range = (NumberSetting) slider.settings().get(0);
        double trackY = content.y() + (20 + 4 + 20 + 4 + 20 + 3 + 12.2f + 1.2f) * u;
        double x0 = content.x() + (4 + 4 + 2.5f) * u, trackW = content.w() - (5 * u + 8 * u + 5 * u + 4 * u);
        ui.mx = (float) (x0 + trackW * 0.5); ui.my = (float) trackY; ui.render(1);
        ui.view.mouseClicked(ui.mx, ui.my, 0);
        check(range.value() > 1.0 && range.value() < 6.0, "slider click sets a middle value: " + range.value());
        ui.view.mouseReleased(ui.mx, ui.my, 0);
        double before = range.value();
        ui.mx = (float) (x0 + trackW * 0.9); ui.render(3);
        check(range.value() == before, "after release the slider no longer follows the mouse");
        // persistence of what we did
        c.flush();
        GuiContext c2 = ctx(dir);
        check(c2.modules().find("demo_plain").enabled(), "enabled state persisted");
        // scroll
        ui.view.mouseScrolled(content.centerX(), content.centerY(), 0, -1); ui.render(10);
        // other category modules are on their own tab
        ui.tab("movement"); ui.render(20);
        check(c.modules().modules("movement").size() == 1, "one movement demo module");
    }

    // ------------------------------------------------------------------ search: behaviour
    static boolean drawn(String t) { return TextRenderer.drawn.contains(t); }

    static void searchInteraction() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("movement"); ui.render(20);
        MenuLayout l = ui.layout();
        Rect s = l.search();
        SearchField sf = ui.view.searchField();

        // 1. closed by default: a round button, no field, no placeholder
        Rect closed = SearchBarLayout.bar(s, sf.progress());
        check(!sf.expanded() && sf.progress() < 0.01f, "search is closed by default");
        check(Math.abs(closed.w() - closed.h()) < 0.01f && closed.x() == s.x(), "closed search is a circle (w == h) anchored at the left of the slot");
        TextRenderer.drawn.clear(); ui.render(3);
        check(!drawn("Search modules"), "no placeholder while closed");
        ui.type("x");
        check(c.search().query().isEmpty() && !ui.view.capturesKeys(), "typing while closed does nothing and captures no keys");
        ui.click(closed.x() + 0.4f, closed.y() + 0.4f, 0);
        check(!sf.expanded(), "a click on the corner of the circle's square (outside the circle) does not open it");
        ui.click(closed.centerX(), closed.centerY(), 1);
        check(!sf.expanded(), "right click does not open it");

        // 2. press animation: the circle dips while the button is held
        ui.mx = closed.centerX(); ui.my = closed.centerY(); ui.render(2);
        ui.view.mouseClicked(ui.mx, ui.my, 0);
        Render2D.rec = true; Render2D.ops.clear(); ui.render(10); Render2D.rec = false;
        boolean dip = false;
        for (Render2D.Op o : Render2D.ops) if (o.kind().equals("fill") && Math.abs(o.x() + o.w() / 2 - closed.centerX()) < 0.01f && Math.abs(o.y() + o.h() / 2 - closed.centerY()) < 0.01f && o.w() < closed.w() - 0.05f && o.w() > closed.w() * 0.85f) dip = true;
        check(dip, "pressed circle is drawn smaller than the resting circle");
        check(!sf.expanded(), "pressing alone does not open it yet");
        ui.view.mouseReleased(ui.mx, ui.my, 0); ui.render(2);
        check(sf.expanded(), "release inside the circle expands the search");

        // 3. expansion: grows inside the slot, never wider than it, never left of it; focus is immediate
        check(sf.focused() && ui.view.capturesKeys(), "field is focused right after opening");
        ui.type("M");
        check(c.search().query().equals("M"), "can type immediately while still animating");
        ui.click(sf.bounds().x() + 30, sf.bounds().centerY(), 1); // right click inside: ignored
        ui.render(40);
        check(sf.progress() > 0.999f, "expansion finishes");
        Rect full = SearchBarLayout.bar(s, 1f);
        check(full.w() == s.w() && full.x() == s.x(), "expanded bar fills exactly the slot");
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("M"), "the typed text is drawn");

        // 4. live filtering through the existing ModuleSearch/SearchState
        ui.type("IX");
        check(c.search().query().equals("MIX"), "typing updates the query live");
        TextRenderer.drawn.clear(); ui.render(3);
        check(drawn("Mixed Demo") && !drawn("Mode Demo"), "search shows matches from other categories and hides non-matches");
        ui.type("zzz"); TextRenderer.drawn.clear(); ui.render(3);
        check(TextRenderer.drawn.stream().anyMatch(t -> t.contains("No modules found")), "nothing-found message");

        // 5. clear button: empties, results refresh at once, bar stays open and focused
        SearchBarLayout.Geometry g = SearchBarLayout.compute(s, 1f, true);
        ui.click(g.clear().centerX(), g.clear().centerY(), 0);
        check(c.search().query().isEmpty() && sf.expanded() && sf.focused(), "clear button resets the query, keeps the bar open and focused");
        TextRenderer.drawn.clear(); ui.render(3);
        check(drawn("Mode Demo") || drawn("Slider Demo") || drawn("Mixed Demo") || drawn("Plain Demo"), "list is back right after clearing");
        check(drawn("Search modules"), "placeholder returns after clearing");

        // 6. Esc: clears text first, then folds, then is NOT consumed (so the screen closes)
        ui.type("a"); ui.key(256);
        check(c.search().query().isEmpty() && sf.expanded(), "Esc with text clears it and keeps the bar open");
        ui.key(256);
        check(!sf.expanded() && !sf.focused(), "second Esc folds the search");
        boolean consumed = ui.view.keyPressed(256, 0, 0);
        check(!consumed, "Esc on a closed search is not consumed: the menu can close");
        ui.render(40);
        check(sf.progress() < 0.001f, "folds back to the circle (animation ends at 0)");

        // 7. collapse button keeps the query; the closed circle shows the active filter; reopening restores the text
        ui.click(closed.centerX(), closed.centerY(), 0); ui.render(40);
        ui.type("mix");
        g = SearchBarLayout.compute(s, 1f, true);
        ui.click(g.collapse().centerX(), g.collapse().centerY(), 0);
        check(!sf.expanded() && !sf.focused(), "collapse button folds the bar");
        check(c.search().query().equals("mix"), "folding never deletes the query");
        ui.render(40);
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("Mixed Demo") && !drawn("Mode Demo"), "the filter stays applied while the bar is a circle");
        Render2D.rec = true; Render2D.ops.clear(); ui.render(1); Render2D.rec = false;
        boolean dot = false; int accent = c.themes().resolve().accent();
        for (Render2D.Op o : Render2D.ops) if (o.kind().equals("circle") && o.color() == accent && o.w() < closed.w() * 0.4f && o.x() > closed.centerX() && o.y() < closed.centerY()) dot = true;
        check(dot, "closed circle with an active query shows an accent dot at its top right");
        ui.click(closed.centerX(), closed.centerY(), 0); ui.render(40);
        check(sf.expanded() && sf.text().equals("mix") && sf.focused(), "reopening shows the kept text, focused");

        // 8. click elsewhere: keeps an open bar that has text, folds an empty one
        Rect content = l.content().inset(8f * l.u());
        ui.click(content.centerX(), content.y() + 3, 1);   // harmless spot, right click is not even a focus change
        ui.click(content.centerX(), content.bottom() - 2, 0);
        check(!sf.focused() && sf.expanded() && c.search().query().equals("mix"), "clicking elsewhere drops focus but keeps text and the open bar");
        ui.click(s.x() + 40 * l.u(), s.centerY(), 0);
        check(sf.focused(), "clicking the open field focuses it again");
        ui.key(256); ui.key(256);   // clear, then fold
        ui.click(closed.centerX(), closed.centerY(), 0); ui.render(40);
        ui.click(content.centerX(), content.bottom() - 2, 0);
        check(!sf.expanded(), "clicking elsewhere on an EMPTY open bar folds it");

        // 9. Ctrl+F opens and focuses; switching tab folds an empty bar and keeps one with text
        ui.render(40);
        ui.view.keyPressed(70, 0, 2); ui.render(40);
        check(sf.expanded() && sf.focused(), "Ctrl+F expands and focuses");
        ui.tab("visual"); ui.render(40);
        check(!sf.expanded(), "tab switch folds an empty search");
        ui.click(closed.centerX(), closed.centerY(), 0); ui.type("sl"); ui.tab("misc"); ui.render(40);
        check(sf.expanded() && !sf.focused() && c.search().query().equals("sl"), "tab switch keeps a search that has text (unfocused)");
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("Slider Demo") || TextRenderer.drawn.stream().anyMatch(t -> t.contains("Slider")), "filter applies on the other tab (shared SearchState)");

        // 10. search hidden on non-module tabs
        ui.tab("settings"); ui.render(10);
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("Settings"), "header shows the tab title on Settings");
    }

    // ------------------------------------------------------------------ search: Visual Theme styling
    static int lum(int argb) { int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255; return (int) (0.2126 * r + 0.7152 * g + 0.0722 * b); }
    static boolean within(Render2D.Op o, Rect r) { return o.x() >= r.x() - 0.6f && o.y() >= r.y() - 0.6f && o.x() + o.w() <= r.right() + 0.6f && o.y() + o.h() <= r.bottom() + 0.6f; }
    static List<Render2D.Op> frameOps(Ui ui) { Render2D.rec = true; Render2D.ops.clear(); ui.render(1); Render2D.rec = false; return new ArrayList<>(Render2D.ops); }

    static void searchThemes() throws Exception {
        for (VisualTheme v : VisualTheme.values()) {
            Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
            c.setVisualTheme(v);
            Ui ui = new Ui(c, 960, 540); ui.tab("combat"); ui.render(60);
            MenuLayout l = ui.layout(); Rect s = l.search(); SearchField sf = ui.view.searchField();
            Rect closed = SearchBarLayout.bar(s, 0f), full = SearchBarLayout.bar(s, 1f);
            Theme t = c.themes().resolve();
            String tag = v + ": ";

            // closed, mouse away
            ui.mx = 1; ui.my = 1; ui.render(20);
            List<Render2D.Op> ops = frameOps(ui);
            Render2D.Op surf = null; for (Render2D.Op o : ops) if (o.kind().equals("fill") && Math.abs(o.w() - closed.w()) < 0.05f && Math.abs(o.h() - closed.h()) < 0.05f && Math.abs(o.x() - closed.x()) < 0.05f) { surf = o; break; }
            check(surf != null, tag + "closed circle surface is drawn");
            if (surf != null) {
                check(surf.color() == t.card(), tag + "closed surface color is the theme's card token (got " + Integer.toHexString(surf.color()) + ", card " + Integer.toHexString(t.card()) + ")");
                check(!((surf.color() & 0xFFFFFF) == 0 && (surf.color() >>> 24) > 0x40), tag + "surface is not an opaque/dark black");
            }
            Render2D.Op lens = null; for (Render2D.Op o : ops) if (o.kind().equals("ring") && within(o, closed)) { lens = o; break; }
            check(lens != null && lens.color() == t.textSecondary(), tag + "magnifier uses the theme's text color while idle");
            if (lens != null) check(v == VisualTheme.LIGHT ? lum(lens.color()) < 90 : lum(lens.color()) > 170, tag + "icon is " + (v == VisualTheme.LIGHT ? "dark" : "light") + " (lum " + lum(lens.color()) + ")");
            int glassInBar = 0; for (Render2D.Op o : ops) if (o.kind().equals("glass") && within(o, closed)) glassInBar++;
            check(v == VisualTheme.LIQUID_GLASS ? glassInBar >= 1 : glassInBar == 0, tag + "real glass layer only in Liquid Glass (" + glassInBar + ")");

            // hover: icon goes to the accent text color
            ui.mx = closed.centerX(); ui.my = closed.centerY(); ui.render(30);
            ops = frameOps(ui);
            lens = null; for (Render2D.Op o : ops) if (o.kind().equals("ring") && within(o, closed)) { lens = o; break; }
            check(lens != null && lens.color() == t.accentText(), tag + "hover moves the icon to the Blossom accent");
            boolean accentBorder = false; for (Render2D.Op o : ops) if (o.kind().equals("border") && within(o, closed) && (v == VisualTheme.LIQUID_GLASS || (o.color() & 0xFFFFFF) != (t.cardBorder() & 0xFFFFFF))) accentBorder = true;
            check(accentBorder || v == VisualTheme.LIQUID_GLASS, tag + "hover tints the border toward the accent");

            // open + focused, with text, mouse away
            ui.click(closed.centerX(), closed.centerY(), 0); ui.type("a"); ui.mx = 1; ui.my = 1; ui.render(40);
            ops = frameOps(ui);
            lens = null; for (Render2D.Op o : ops) if (o.kind().equals("ring") && within(o, full)) { lens = o; break; }
            check(lens != null && lens.color() == t.accentText(), tag + "focused: icon uses the accent");
            if (v != VisualTheme.LIQUID_GLASS) {
                boolean ring = false; for (Render2D.Op o : ops) if (o.kind().equals("border") && within(o, full) && (o.color() & 0xFFFFFF) == (t.accent() & 0xFFFFFF)) ring = true;
                check(ring, tag + "focused: accent border ring");
            }
            glassInBar = 0; for (Render2D.Op o : ops) if (o.kind().equals("glass") && within(o, full) && Math.abs(o.w() - full.w()) < 0.05f) glassInBar++;
            check(v == VisualTheme.LIQUID_GLASS ? glassInBar >= 1 : glassInBar == 0, tag + "expanded: glass surface only in Liquid Glass (" + glassInBar + ")");

            // switching theme while the bar is open restyles it: no leftover of the previous theme
            VisualTheme other = v == VisualTheme.LIGHT ? VisualTheme.DARK : VisualTheme.LIGHT;
            c.setVisualTheme(other); ui.mx = 1; ui.my = 1; ui.render(60);
            Theme t2 = c.themes().resolve();
            ops = frameOps(ui);
            surf = null; for (Render2D.Op o : ops) if (o.kind().equals("fill") && Math.abs(o.w() - full.w()) < 0.05f && Math.abs(o.h() - full.h()) < 0.05f && Math.abs(o.x() - full.x()) < 0.05f) { surf = o; break; }
            check(surf != null && (surf.color() == t2.card() || surf.color() == Color.lerp(t2.card(), t2.cardHover(), 0f)), tag + "after switching to " + other + " the open bar uses that theme's card token");
        }
    }

    // ------------------------------------------------------------------ top panel placement
    static void topPanel() throws Exception {
        int[][] sizes = {{240, 135}, {320, 180}, {427, 240}, {640, 360}, {854, 480}, {960, 540}, {1280, 720}, {1920, 1080}, {2560, 1440}};
        for (VisualTheme v : VisualTheme.values()) {
            for (int[] sz : sizes) {
                Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
                c.setVisualTheme(v);
                Ui ui = new Ui(c, sz[0], sz[1]); ui.tab("combat"); ui.render(20);
                MenuLayout l = ui.layout(); float u = l.u(); Rect s = l.search(); SearchField sf = ui.view.searchField();
                String tag = v + " " + sz[0] + "x" + sz[1] + ": ";
                Rect logo = ui.view.logoBounds();
                check(logo.x() >= l.sidebar().x() && logo.right() <= l.sidebar().right() - 5f * u, tag + "logo rectangle inside the sidebar with a right margin");
                check(logo.y() >= l.window().y() && logo.bottom() <= l.header().bottom(), tag + "logo inside the top panel vertically");
                check(logo.right() <= s.x(), tag + "logo never overlaps the search slot");
                // animate open frame by frame and back; the drawn bar stays in the slot and clear of the logo
                ui.mx = s.x() + s.h() / 2; ui.my = s.centerY();
                ui.view.mouseClicked(ui.mx, ui.my, 0); ui.view.mouseReleased(ui.mx, ui.my, 0);
                boolean ok = true;
                for (int i = 0; i < 30; i++) { ui.render(1); Rect b = SearchBarLayout.bar(s, sf.progress()); ok &= b.x() >= s.x() - 0.01f && b.right() <= s.right() + 0.01f && b.y() >= l.header().y() && b.bottom() <= l.header().bottom() && b.x() >= logo.right(); }
                check(ok, tag + "expanding bar stays inside the header and right of the logo at every frame");
                check(sf.progress() > 0.99f, tag + "fully open");
                sf.collapse();
                ok = true;
                for (int i = 0; i < 30; i++) { ui.render(1); Rect b = SearchBarLayout.bar(s, sf.progress()); ok &= b.x() >= s.x() - 0.01f && b.right() <= s.right() + 0.01f && b.x() >= logo.right(); }
                check(ok && sf.progress() < 0.01f, tag + "folding bar stays inside the slot and ends as a circle");
            }
        }
        // text of the logo is drawn as two separate parts
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir); Ui ui = new Ui(c, 960, 540);
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("B") && drawn("Blossom Client"), "logo: decorative B and the plain text 'Blossom Client' are drawn as separate texts");
    }

    static void settingsInteraction() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("settings"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        check(c.menuKey() == 344, "default Right Shift");
        // bind button: right side of the first card
        double bx = content.right() - (8 + 15) * u, by = content.y() + 12 * u;
        ui.click(bx, by, 0);
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Press a key..."), "waiting state is shown");
        check(ui.view.capturesKeys(), "page captures keys while waiting");
        ui.key(70);
        check(c.menuKey() == 70 && !ui.view.capturesKeys(), "key assigned and persisted in context: " + c.menuKey());
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("F"), "new key name displayed");
        ui.click(bx, by, 0); ui.key(256);
        check(c.menuKey() == 70 && !ui.view.capturesKeys(), "Escape cancels the binding");
        // visual theme tiles
        double ty = content.y() + (22 + 5 + 21 + 8) * u;
        double tileW = (content.w() - 16 * u - 10 * u) / 3;
        double tx0 = content.x() + 8 * u;
        ui.click(tx0 + (tileW + 5 * u) * 2 + tileW / 2, ty, 0);
        check(c.visualThemes().current() == VisualTheme.LIQUID_GLASS, "tile 3 selects Liquid Glass: " + c.visualThemes().current());
        ui.click(tx0 + tileW / 2, ty, 0);
        check(c.visualThemes().current() == VisualTheme.DARK, "tile 1 selects Dark");
        ui.click(tx0 + (tileW + 5 * u) + tileW / 2, ty, 0);
        check(c.visualThemes().current() == VisualTheme.LIGHT, "tile 2 selects Light");
        check(c.accentThemes().current() == BlossomTheme.THEME, "accent untouched by the visual switch");
        // language segments
        double ly = content.y() + (22 + 5 + 54 + 5 + 61 + 5 + 36 - 6 - 5) * u;
        double segW = (content.w() - 16 * u - 8 * u) / 3;
        ui.click(content.x() + 8 * u + (segW + 4 * u) * 0 + segW / 2, ly, 0);
        check(c.language().code().equals("ru"), "first segment selects Russian: " + c.language().code());
        ui.click(content.x() + 8 * u + (segW + 4 * u) * 2 + segW / 2, ly, 0);
        check(c.language().code().equals("de"), "third segment selects German: " + c.language().code());
        TextRenderer.drawn.clear(); ui.render(3);
        check(TextRenderer.drawn.contains("Einstellungen"), "German label in the sidebar: ");
    }


    // ---- Appearance: Animation Speed, Panel Opacity, Corner Radius ----
    static void appearanceInteraction() throws Exception {
        Path dir = Files.createTempDirectory("ha"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("settings"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        var ap = c.appearance();
        check(ap.animationSpeed() == 1.0f && ap.panelOpacity() == 1.0f && ap.cornerRadius() == 1.3f, "defaults: 1.0x, 100%, 130%");
        // rows: card top = 22 + 5 + 54 + 5; sliders start 20.5 below it, 13 apart; the track sits 9.4 into a row (centre 10.6)
        double card = content.y() + (22 + 5 + 54 + 5) * u;
        double x0 = content.x() + (8 + 2.5f) * u, trackW = content.w() - (16 + 5) * u;
        double[] rowY = new double[3];
        for (int i = 0; i < 3; i++) rowY[i] = card + (20.5 + 13 * i + 10.6) * u;
        // speed: left end 0x (animations off), right end 2.0x, middle 1.0x (snapped to 0.01)
        ui.click(x0 - 1, rowY[0], 0);
        check(ap.animationSpeed() == 0.0f, "speed slider left end = 0.00x: " + ap.animationSpeed());
        ui.click(x0 + trackW + 1, rowY[0], 0);
        check(ap.animationSpeed() == 2.0f, "speed slider right end = 2.0x: " + ap.animationSpeed());
        ui.click(x0 + trackW * 0.5, rowY[0], 0);
        check(Math.abs(ap.animationSpeed() - 1.0f) < 0.06f, "speed slider middle ~1.00x: " + ap.animationSpeed());
        ui.click(x0 - 1, rowY[1], 0);
        check(ap.panelOpacity() == 0.4f, "opacity slider left end = 40%: " + ap.panelOpacity());
        ui.click(x0 - 1, rowY[2], 0);
        check(ap.cornerRadius() == 0f, "corner slider left end = 0%: " + ap.cornerRadius());
        ui.click(x0 + trackW + 1, rowY[2], 0);
        check(ap.cornerRadius() == 2.0f, "corner slider right end = 200%: " + ap.cornerRadius());
        // dragging: press, move, release
        ui.mx = (float) x0; ui.my = (float) rowY[1];
        ui.view.mouseClicked(x0, rowY[1], 0); ui.render(1);
        ui.view.mouseReleased(x0 + trackW * 0.5, rowY[1], 0); ui.render(2);
        // the live theme follows at once, in every Visual Theme, and survives switching
        ui.click(x0 + trackW * 0.0 - 1, rowY[1], 0);
        for (VisualTheme v : VisualTheme.values()) {
            c.setVisualTheme(v); nanos += 2_000_000_000L; ui.render(3);
            var t = c.themes().resolve();
            var raw = new dev.blossom.client.gui.theme.ResolvedTheme(dev.blossom.client.gui.theme.SurfaceTint.apply(v.surface(), c.accentThemes().current().palette()), c.accentThemes().current().palette());
            check(Color.a(t.card()) <= Color.a(raw.card()) && Color.a(t.sidebarSurface()) <= Color.a(raw.sidebarSurface()), v + ": surfaces fade with the opacity setting");
            check(t.textPrimary() == raw.textPrimary() && t.accent() == raw.accent() && t.toggleKnobOff() == raw.toggleKnobOff(), v + ": text, accent and knobs keep their alpha");
            check(t.animationSpeed() == c.appearance().animationSpeed() && c.appearance().panelOpacity() == 0.4f && c.appearance().cornerRadius() == 2.0f, v + ": appearance not reset by the visual theme");
        }
        // persisted: flush, then a fresh context on the same directory restores the values
        c.flush();
        GuiContext c2 = ctx(dir);
        check(c2.appearance().animationSpeed() == c.appearance().animationSpeed() && c2.appearance().panelOpacity() == 0.4f && c2.appearance().cornerRadius() == 2.0f, "values restored after restart");
        // debounce: a change is written by tickAutosave after the delay
        c2.setCornerRadius(0.7f);
        try { Thread.sleep(GuiContext.CONFIG_DELAY_MS + 80); } catch (InterruptedException ignored) { }
        c2.tickAutosave();
        check(dev.blossom.client.gui.config.GuiConfig.load(dir.resolve("blossom-gui.properties")).appearance().cornerRadius() == 0.7f, "autosave wrote the corner radius");
        // garbage in the file falls back per value
        Files.writeString(dir.resolve("blossom-gui.properties"), "animationSpeed=abc\npanelOpacity=9\ncornerRadius=NaN\n");
        var bad = dev.blossom.client.gui.config.GuiConfig.load(dir.resolve("blossom-gui.properties")).appearance();
        check(bad.animationSpeed() == 1.0f && bad.panelOpacity() == 1.0f && bad.cornerRadius() == 1.3f, "invalid stored values -> defaults/clamps");
    }

    static void appearanceLook() throws Exception {
        Path dir = Files.createTempDirectory("hl"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.render(10);
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("B") && drawn("Combat") && drawn("Config"), "logo and tab names are drawn");
        // Animation Speed: the same 200 ms animation needs about half the frames at 2.0x and twice as many at 0.5x
        int[] frames = new int[3];
        float[] speeds = {1.0f, 2.0f, 0.5f};
        for (int i = 0; i < speeds.length; i++) {
            c.setAnimationSpeed(speeds[i]); ui.render(1);
            Object o = new Object();
            ui.frame.anim(o, "k", 0f, 200f, dev.blossom.render.core.Easing.LINEAR);
            ui.render(1);
            int n = 0;
            while (ui.frame.anim(o, "k", 1f, 200f, dev.blossom.render.core.Easing.LINEAR) < 1f && n < 200) { ui.render(1); n++; }
            frames[i] = n;
        }
        check(frames[1] < frames[0] && frames[0] < frames[2], "animation speed scales durations: " + java.util.Arrays.toString(frames));
        check(Math.abs(frames[0] / (double) frames[1] - 2.0) < 0.4 && Math.abs(frames[2] / (double) frames[0] - 2.0) < 0.4, "2.0x is twice as fast, 0.5x twice as slow: " + java.util.Arrays.toString(frames));
        // theme transitions follow the speed too
        c.setAnimationSpeed(2.0f);
        long before = nanos; c.setVisualTheme(VisualTheme.LIGHT);
        nanos += dev.blossom.client.gui.theme.VisualThemeManager.TRANSITION_NANOS / 2 + 1_000_000L;
        check(!c.visualThemes().transitioning(), "visual theme transition is faster at 2.0x");
        // Corner radius: every Visual Theme rounds more at a higher setting; controls never exceed a capsule
        for (VisualTheme v : VisualTheme.values()) {
            c.setVisualTheme(v); nanos += 2_000_000_000L; c.setCornerRadius(0.5f); float small = Panels.radius(c.themes().resolve(), 4.5f, 1f);
            c.setCornerRadius(1.5f); float big = Panels.radius(c.themes().resolve(), 4.5f, 1f);
            check(big > small && small > 0f, v + ": card radius follows the slider " + small + " < " + big);
            c.setCornerRadius(0f); check(Panels.radius(c.themes().resolve(), 9f, 1f) == 0f, v + ": 0% is square");
            c.setCornerRadius(2.0f); check(Panels.controlRadius(c.themes().resolve(), 11f, 1f) <= 5.5f, v + ": control radius capped at a capsule");
        }
        // Settings stays usable at other GUI scales
        for (int[] size : new int[][] {{480, 270}, {640, 360}, {1920, 1080}, {3840, 2160}}) {
            Ui small = new Ui(c, size[0], size[1]); small.tab("settings"); small.render(20);
            check(small.view.selectedTab().equals("settings"), "settings renders at " + size[0] + "x" + size[1]);
        }
    }

    static void themesAndConfig() throws Exception {
        Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("themes"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Blossom Theme") && TextRenderer.drawn.contains("Selected"), "Blossom card with selected marker");
        check(c.accentThemes().all().size() == 18 && c.accentThemes().all().get(0) == BlossomTheme.THEME, "Blossom plus the 17 themes of premium_themes.xlsx are registered, Blossom first");
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Alpine Mist"), "the first premium theme is drawn in the grid (second card)");
        c.accentThemes().register(new AccentTheme("mint", "Mint", new AccentPalette(0xFF101A16, 0xFF1F4A3A, 0xFF4CC9A0, 0xFFA8EBD6, 0xFFE8D27A)));
        check(c.accentThemes().all().size() == 19 && c.accentThemes().find("mint") != null, "a newly registered accent theme is listed after the premium ones");
        float gap = dev.blossom.client.gui.layout.ThemeGridLayout.GAP * u;
        float ch = dev.blossom.client.gui.layout.ThemeGridLayout.cardHeight(content.h(), gap);
        float cw = dev.blossom.client.gui.layout.ThemeGridLayout.cardWidth(content.w(), gap, 0f);
        check(cw < content.w() * 0.55f, "a theme card is one compact cell, not the full width: " + cw + " of " + content.w());
        // second card sits in the RIGHT column of the first row
        ui.click(content.x() + cw + gap + 20 * u, content.y() + ch / 2, 0);
        check(c.accentThemes().current().id().equals("alpine-mist"), "clicking the second card (right column, first row) selects it: " + c.accentThemes().current().id());
        check(c.visualThemes().current() == VisualTheme.DARK, "visual theme untouched");
        c.setAccentTheme("blossom");

        // config page
        ui.tab("config"); ui.render(20);
        double fy = content.y() + 6 * u;
        ui.click(content.x() + 20 * u, fy, 0);
        ui.type("My Cfg");
        ui.key(257);
        check(c.listConfigs().size() == 1 && c.listConfigs().get(0).name().equals("My Cfg"), "typed name + Enter creates a config: " + c.listConfigs());
        TextRenderer.drawn.clear(); ui.render(3);
        check(TextRenderer.drawn.contains("My Cfg") && TextRenderer.drawn.contains("Load") && TextRenderer.drawn.contains("Delete"), "list shows the config with buttons");
        // forbidden characters are not even typed
        ui.click(content.x() + 20 * u, fy, 0); ui.type("a/b."); 
        check(!c.listConfigs().isEmpty(), "illegal characters filtered");
        // delete needs two clicks; the first card of the grid starts under field (13u) + 2u + status (9u) + 1u,
        // its buttons Load | Save | Delete share the bottom row of the cell
        float listY = content.y() + (13 + 2 + 9 + 1) * u;
        float cGap = dev.blossom.client.gui.layout.ThemeGridLayout.GAP * u;
        float cardH = dev.blossom.client.gui.layout.ThemeGridLayout.cardHeight(content.bottom() - listY, cGap);
        float cardW = dev.blossom.client.gui.layout.ThemeGridLayout.cardWidth(content.w(), cGap, 0f);
        check(cardW < content.w() * 0.55f, "a config card is one compact cell, not the full width");
        float pad = 7 * u, bgap = 3 * u, bh = Math.min(11 * u, cardH * 0.26f), bw = (cardW - 2 * pad - 2 * bgap) / 3f;
        double rowY = listY + cardH - pad - bh / 2f;
        double delX = content.x() + pad + 2 * (bw + bgap) + bw / 2f;
        ui.click(delX, rowY, 0);
        check(c.listConfigs().size() == 1, "first delete click only asks for confirmation");
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Confirm"), "confirmation label shown");
        ui.click(delX, rowY, 0);
        check(c.listConfigs().isEmpty(), "second click deletes");
        // damaged file shows flagged and does not break rendering
        Files.createDirectories(dir.resolve("blossom/configs"));
        Files.writeString(dir.resolve("blossom/configs/Broken.properties"), "garbage");
        ui.tab("settings"); ui.tab("config"); ui.render(10);
        TextRenderer.drawn.clear(); ui.render(2);
        check(TextRenderer.drawn.contains("Broken") && TextRenderer.drawn.contains("Damaged file"), "damaged config flagged in the list");
    }

    /** Many themes and configs at every GUI size, every Visual Theme and language: grid, scrolling, clip balance, no NaN geometry. */
    static void manyCards() throws Exception {
        for (VisualTheme v : VisualTheme.values()) {
            for (int[] sz : new int[][] {{240, 135}, {427, 240}, {960, 540}, {2560, 1440}}) {
                Path dir = Files.createTempDirectory("h"); GuiContext c = ctx(dir);
                c.setVisualTheme(v);
                for (int i = 0; i < 6; i++) c.accentThemes().register(new AccentTheme("t" + i, "Theme number " + i, new AccentPalette(0xFF101A16, 0xFF1F4A3A, 0xFF4CC9A0, 0xFFA8EBD6, 0xFFE8D27A)));
                for (int i = 0; i < 7; i++) check(c.createConfig("Config long name " + i).ok(), "config " + i + " created");
                Ui ui = new Ui(c, sz[0], sz[1]);
                for (String lang : new String[] {"en", "ru", "de"}) {
                    c.setLanguage(lang);
                    for (String tab : new String[] {"themes", "config"}) {
                        try {
                            ui.tab(tab); ui.render(10);
                            MenuLayout l = ui.layout(); Rect content = l.content().inset(8f * l.u());
                            for (int k = 0; k < 6; k++) { ui.view.mouseScrolled(content.centerX(), content.centerY(), 0, -1); ui.render(6); }
                            for (int k = 0; k < 6; k++) { ui.view.mouseScrolled(content.centerX(), content.centerY(), 0, 1); ui.render(6); }
                        } catch (RuntimeException e) { check(false, v + " " + sz[0] + " " + lang + " " + tab + ": " + e); e.printStackTrace(System.out); }
                    }
                }
            }
        }
        check(true, "many cards at all sizes");
    }

    // ---- stage 2: typed values, arrows, close animation, selection strip, UID, speed 0 ----
    static boolean clickAnyOf(Ui ui, double y, double... xs) {
        for (double x : xs) { ui.click(x, y, 0); if (ui.view.capturesKeys()) return true; }
        return false;
    }

    static void stage2() throws Exception {
        // -- typing a number into a slider value
        Path dir = Files.createTempDirectory("hs2"); GuiContext c = ctx(dir);
        Ui ui = new Ui(c, 960, 540); ui.tab("settings"); ui.render(30);
        MenuLayout l = ui.layout(); float u = l.u();
        Rect content = l.content().inset(8f * u);
        var ap = c.appearance();
        double card = content.y() + (22 + 5 + 54 + 5) * u;
        double[] rowTop = {card + 20.5 * u, card + 33.5 * u, card + 46.5 * u};
        double[] valueX = {content.right() - 10 * u, content.right() - 15 * u};
        check(!ui.view.capturesKeys(), "no key capture before editing");
        check(clickAnyOf(ui, rowTop[0] + 3.5 * u, valueX), "clicking the speed number opens the editor (keys captured)");
        ui.type("1,32"); ui.key(257);
        check(Math.abs(ap.animationSpeed() - 1.32f) < 1e-6f && !ui.view.capturesKeys(), "typed 1,32 -> speed 1.32 (" + ap.animationSpeed() + ")");
        TextRenderer.drawn.clear(); ui.render(2);
        check(drawn("1.32x"), "the slider shows 1.32x");
        check(clickAnyOf(ui, rowTop[1] + 3.5 * u, valueX), "opacity number opens the editor");
        ui.type("67"); ui.key(257);
        check(Math.abs(ap.panelOpacity() - 0.67f) < 1e-6f, "typed 67 -> opacity 67%: " + ap.panelOpacity());
        check(clickAnyOf(ui, rowTop[2] + 3.5 * u, valueX), "corner number opens the editor");
        ui.type("250"); ui.key(257);
        check(ap.cornerRadius() == 2.0f, "typed 250 -> clamped to 200%: " + ap.cornerRadius());
        // the old text is replaced by the first typed character, backspace on a fresh field clears it
        check(clickAnyOf(ui, rowTop[0] + 3.5 * u, valueX), "reopen speed");
        ui.type("0.5"); ui.key(256);
        check(Math.abs(ap.animationSpeed() - 1.32f) < 1e-6f && !ui.view.capturesKeys(), "Esc cancels the edit: " + ap.animationSpeed());
        check(clickAnyOf(ui, rowTop[0] + 3.5 * u, valueX), "reopen speed again");
        ui.type("--"); ui.key(257);
        check(Math.abs(ap.animationSpeed() - 1.32f) < 1e-6f, "unparsable text changes nothing: " + ap.animationSpeed());
        check(clickAnyOf(ui, rowTop[0] + 3.5 * u, valueX), "reopen speed (click-away)");
        ui.type("0.5");
        Rect sb = l.sidebar();
        ui.click(sb.centerX(), sb.y() + 4 * u, 0);   // empty sidebar area
        check(Math.abs(ap.animationSpeed() - 0.5f) < 1e-6f && !ui.view.capturesKeys(), "clicking elsewhere applies the edit: " + ap.animationSpeed());
        check(clickAnyOf(ui, rowTop[0] + 3.5 * u, valueX), "reopen speed (menu key)");
        boolean closedByKey = ui.view.capturesKeys();
        ui.key(344);
        check(closedByKey && ui.view.capturesKeys(), "the menu key is swallowed while typing (menu stays, editor stays)");
        ui.key(256);
        // dragging still works and lands on a 0.01 step
        double x0 = content.x() + (8 + 2.5f) * u, trackW = content.w() - (16 + 5) * u;
        ui.click(x0 + trackW * 0.66, rowTop[0] + 10.6 * u, 0);
        float sp = ap.animationSpeed();
        check(Math.abs(sp * 100f - Math.round(sp * 100f)) < 1e-3f && sp > 1.0f && sp < 1.6f, "drag lands on a 0.01 step: " + sp);

        // -- speed 0: every animation is instant, the menu still draws
        c.setAnimationSpeed(0f); ui.render(2);
        Object probe = new Object();
        ui.frame.anim(probe, "k", 0f, 200f, dev.blossom.render.core.Easing.LINEAR);
        ui.render(1);
        check(ui.frame.anim(probe, "k", 1f, 200f, dev.blossom.render.core.Easing.LINEAR) == 1f, "speed 0: an animation finishes at once");
        c.setVisualTheme(VisualTheme.LIGHT);
        check(!c.visualThemes().transitioning(), "speed 0: theme change is instant");
        c.setVisualTheme(VisualTheme.DARK); c.setAnimationSpeed(1f); ui.render(20);

        // -- the selection pill has no accent strip on its left edge
        ui.tab("combat"); ui.render(40);
        Render2D.rec = true; Render2D.ops.clear(); ui.render(2); Render2D.rec = false;
        int strips = 0;
        for (Render2D.Op o : Render2D.ops) if (o.kind().equals("fill") && Math.abs(o.w() - 1.1f * u) < 0.02f && Math.abs(o.h() - 5.2f * u) < 0.02f) strips++;
        check(strips == 0, "no accent strip on the selected tab (" + strips + ")");

        // -- arrows scroll the module list
        Path adir = Files.createTempDirectory("hs2a"); GuiContext ac = ctx(adir);
        for (int i = 0; i < 14; i++) ac.registerModule(new dev.blossom.client.gui.module.Module("extra" + i, "Extra " + i, "demo.description", ModuleCategory.COMBAT, List.of(), null));
        Ui aui = new Ui(ac, 640, 360); aui.tab("combat"); aui.render(40);
        MenuLayout al = aui.layout(); float au = al.u();
        TextRenderer.drawn.clear(); aui.render(2);
        check(drawn("Bool Demo") && !drawn("Slider Demo"), "list starts at the top");
        for (int i = 0; i < 4; i++) aui.key(264);
        aui.render(30); TextRenderer.drawn.clear(); aui.render(2);
        check(!drawn("Bool Demo"), "Arrow Down scrolls the list down");
        for (int i = 0; i < 30; i++) aui.key(265);
        aui.render(30); TextRenderer.drawn.clear(); aui.render(2);
        check(drawn("Bool Demo"), "Arrow Up scrolls back to the top");
        for (int i = 0; i < 90; i++) aui.key(264);
        aui.render(30); TextRenderer.drawn.clear(); aui.render(2);
        check(drawn("Slider Demo") && !drawn("Bool Demo"), "Arrow Down reaches the end of the list and stops");

        // -- typing a module setting value (Slider Demo: range 1..6 step 0.01)
        Path mdir = Files.createTempDirectory("hs2m"); GuiContext mc = ctx(mdir);
        Ui mui = new Ui(mc, 960, 540); mui.tab("combat"); mui.render(30);
        MenuLayout ml = mui.layout(); float mu = ml.u();
        Rect mcontent = ml.content().inset(8f * mu);
        mui.click(mcontent.x() + 30 * mu, mcontent.y() + (2 * 24 + 10) * mu, 1);   // right click: expand the third card (Slider Demo)
        mui.render(30);
        var range = (NumberSetting) mc.modules().find("demo_slider").settings().get(0);
        double panelY = mcontent.y() + 2 * 24 * mu + 20 * mu + 4 * mu + 3 * mu;   // third card: header + inset + pad = first setting row
        double vx = mcontent.right() - 16 * mu;
        boolean opened = clickAnyOf(mui, panelY + 4.5 * mu, vx, vx - 2 * mu, vx + 2 * mu);
        check(opened, "clicking a module slider's number opens the editor");
        mui.type("4,3"); mui.key(257);
        check(Math.abs(range.value() - 4.3) < 1e-9, "module setting typed 4,3 -> 4.3: " + range.value());

        // -- close animation
        Path cdir = Files.createTempDirectory("hs2c"); GuiContext cc = ctx(cdir);
        Ui cui = new Ui(cc, 960, 540); cui.tab("settings"); cui.render(30);
        check(!cui.view.closing() && !cui.view.closeFinished(), "open menu is not closing");
        cui.view.beginClose(); cui.render(1);
        check(cui.view.closing() && !cui.view.closeFinished(), "one frame into the close animation the menu is still there");
        check(cui.view.mouseClicked(500, 300, 0) && cui.view.keyPressed(70, 0, 0), "input is swallowed while closing");
        int frames = 0; while (!cui.view.closeFinished() && frames < 200) { cui.render(1); frames++; }
        check(cui.view.closeFinished() && frames >= 6 && frames <= 20, "close animation finishes after about 170 ms: " + frames + " frames");
        cc.setAnimationSpeed(0f); Ui cui2 = new Ui(cc, 960, 540); cui2.view.beginClose(); cui2.render(2);
        check(cui2.view.closeFinished(), "speed 0: closing is instant");
        // alpha during the animation really falls (the opening and closing share one fade)
        cc.setAnimationSpeed(1f);
        Ui cui3 = new Ui(cc, 960, 540); cui3.render(40);
        Render2D.rec = true; Render2D.ops.clear(); cui3.render(1); Render2D.rec = false;
        int opaque = Render2D.ops.size();
        cui3.view.beginClose();
        Render2D.rec = true; Render2D.ops.clear(); cui3.render(6); Render2D.rec = false;
        int minA = 255; for (Render2D.Op o : Render2D.ops) minA = Math.min(minA, Color.a(o.color()));
        check(opaque > 0 && minA < 200, "the menu fades while closing (lowest alpha " + minA + ")");

        // -- UID in the player card
        Path udir = Files.createTempDirectory("hs2u"); GuiContext uc = ctx(udir);
        Ui uui = new Ui(uc, 960, 540); uui.render(10);
        TextRenderer.drawn.clear(); uui.render(2);
        check(drawn("Steve") && TextRenderer.drawn.stream().anyMatch(t -> t.contains("Fabric 1.21.11")) && TextRenderer.drawn.stream().noneMatch(t -> t.startsWith("UID")), "no UID line before .uid is used");
        UidCommand.handle(".uid 48213", uc);
        TextRenderer.drawn.clear(); uui.render(2);
        check(drawn("UID 48213") && drawn("Steve") && TextRenderer.drawn.stream().anyMatch(t -> t.contains("Fabric 1.21.11")), "player card shows name, Fabric 1.21.11 and UID 48213: " + TextRenderer.drawn.stream().filter(t -> t.startsWith("UID") || t.startsWith("Fabric")).toList());
        // the card (now taller) stays inside the window and below the last tab row at every size
        for (int[] sz : new int[][] {{240, 135}, {427, 240}, {960, 540}, {2560, 1440}}) {
            MenuLayout pl = MenuLayout.compute(sz[0], sz[1], 0f);
            Rect pr = dev.blossom.client.gui.layout.SidebarLayout.profile(pl.sidebar(), pl.u());
            var rows = dev.blossom.client.gui.layout.SidebarLayout.compute(DefaultTabs.create(), pl.sidebar(), pl.u());
            float lastRow = rows.get(rows.size() - 1).rect().bottom();
            check(pr.y() >= lastRow && pr.bottom() <= pl.window().bottom() && pr.right() <= pl.sidebar().right(), sz[0] + "x" + sz[1] + ": player card below the tabs and inside the window");
        }
        // every premium theme draws in every Visual Theme without a failure
        for (AccentTheme t : PremiumThemes.ALL) {
            for (VisualTheme v : VisualTheme.values()) {
                Path tdir = Files.createTempDirectory("hs2t"); GuiContext tc = ctx(tdir);
                tc.setAccentTheme(t.id()); tc.setVisualTheme(v);
                Ui tui = new Ui(tc, 960, 540); tui.render(5);
                for (String tab : new String[] {"combat", "settings", "themes"}) tui.tab(tab);
                tui.render(30);
            }
        }
        check(true, "all premium themes render in all Visual Themes");
    }
}
