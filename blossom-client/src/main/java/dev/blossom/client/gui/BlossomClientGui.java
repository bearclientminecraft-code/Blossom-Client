package dev.blossom.client.gui;

import dev.blossom.client.gui.i18n.Localization;
import dev.blossom.client.gui.module.DemoModules;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.nav.DefaultTabs;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.page.ConfigPage;
import dev.blossom.client.gui.page.ModuleListPage;
import dev.blossom.client.gui.page.SettingsPage;
import dev.blossom.client.gui.page.ThemesPage;
import dev.blossom.client.gui.screen.BlossomMenuScreen;
import dev.blossom.client.gui.screen.MinecraftPlayerInfo;
import dev.blossom.client.gui.ui.PageRegistry;
import dev.blossom.render.mc.BlossomLog;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Service holder for the GUI. The client's module system registers its modules with
 * {@code BlossomClientGui.context().registerModule(...)}; the menu then lists, sorts, searches and persists them.
 */
public final class BlossomClientGui {
    private static GuiContext context;
    private static final TabRegistry TABS = DefaultTabs.create();
    private static final PageRegistry PAGES = new PageRegistry();

    private BlossomClientGui() {}

    public static synchronized void init(Path configDir) {
        GuiLog.sink(BlossomLog.LOG::warn);
        context = new GuiContext(configDir, path -> BlossomClientGui.class.getResourceAsStream(path), Locale.getDefault(),
            new MinecraftPlayerInfo(), System::nanoTime, System::currentTimeMillis);
        for (ModuleCategory c : ModuleCategory.values()) {
            PAGES.register(c.tabId(), () -> new ModuleListPage(context, c));
        }
        PAGES.register("settings", () -> new SettingsPage(context));
        PAGES.register("themes", () -> new ThemesPage(context));
        PAGES.register("config", () -> new ConfigPage(context));

        // Demo entries (no game logic) so the menu can be checked in a dev run; see DemoModules.
        String flag = System.getProperty("blossom.gui.demo");
        boolean demo = flag != null ? Boolean.parseBoolean(flag) : FabricLoader.getInstance().isDevelopmentEnvironment();
        if (demo) {
            DemoModules.register(context::registerModule);
            BlossomLog.LOG.info("Blossom GUI: demo modules registered ({} modules)", context.modules().all().size());
        }
        BlossomLog.LOG.info("Blossom GUI initialized (language {})", context.language().code());
    }

    /** @throws IllegalStateException before {@link #init(Path)} */
    public static GuiContext context() {
        if (context == null) throw new IllegalStateException("BlossomClientGui.init() has not been called");
        return context;
    }

    public static boolean initialized() { return context != null; }

    public static TabRegistry tabs() { return TABS; }

    public static PageRegistry pages() { return PAGES; }

    public static synchronized void open() {
        GuiContext ctx = context();
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> mc.setScreen(new BlossomMenuScreen(ctx, TABS, PAGES)));
    }
}
