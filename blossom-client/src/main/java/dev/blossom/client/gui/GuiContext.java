package dev.blossom.client.gui;

import dev.blossom.client.gui.api.ModuleDescriptor;
import dev.blossom.client.gui.api.PlayerInfo;
import dev.blossom.client.gui.config.GuiConfig;
import dev.blossom.client.gui.i18n.Localization;
import dev.blossom.client.gui.i18n.LocalizationManager;
import dev.blossom.client.gui.input.KeyEdge;
import dev.blossom.client.gui.module.ModuleRegistry;
import dev.blossom.client.gui.module.SearchState;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.client.gui.profile.AtomicFiles;
import dev.blossom.client.gui.profile.ConfigName;
import dev.blossom.client.gui.profile.ProfileCodec;
import dev.blossom.client.gui.profile.ProfileData;
import dev.blossom.client.gui.profile.ProfileException;
import dev.blossom.client.gui.profile.ProfileStore;
import dev.blossom.client.gui.theme.AccentThemeManager;
import dev.blossom.client.gui.theme.Appearance;
import dev.blossom.client.gui.theme.ThemeEngine;
import dev.blossom.client.gui.theme.VisualTheme;
import dev.blossom.client.gui.theme.VisualThemeManager;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.LongSupplier;

/**
 * All GUI services in one object: persistent GUI settings, localization, the two theme managers, the module
 * registry, config profiles and the menu key. No Minecraft types, so it is exercised by the self-test.
 * Client thread only.
 *
 * Persistence: GUI settings (language, themes, menu key, last tab) are written immediately to
 * config/blossom-gui.properties; module state (enabled flags and settings) is written debounced to
 * config/blossom/modules.properties; named configs live in config/blossom/configs/NAME.properties.
 */
public final class GuiContext {
    /** Result of a config action; {@code messageKey} is localized with {@code detail} as {0}. */
    public record Outcome(boolean ok, String messageKey, String detail) {}

    public static final long AUTOSAVE_DELAY_MS = 600L;
    /** Sliders change values on every mouse move: the GUI config is written once the value has settled. */
    public static final long CONFIG_DELAY_MS = 300L;

    private final GuiConfig config;
    private final LocalizationManager lang;
    private final ThemeEngine themes;
    private final ModuleRegistry modules = new ModuleRegistry();
    private final ProfileStore profiles;
    private final Path modulesFile;
    private final SearchState search = new SearchState();
    private final KeyEdge menuKeyEdge = new KeyEdge();
    private final PlayerInfo player;
    private final LongSupplier millis;

    private ProfileData storedModules;
    private boolean modulesDirty;
    private long lastChangeMillis;
    private boolean configDirty;
    private long lastConfigChangeMillis;

    public GuiContext(Path configDir, Localization.ResourceOpener resources, Locale systemLocale, PlayerInfo player,
                      LongSupplier nanoClock, LongSupplier millisClock) {
        this.player = player;
        this.millis = millisClock;
        this.config = GuiConfig.load(configDir.resolve("blossom-gui.properties"));
        if (config.loadError() != null) GuiLog.warn("GUI config unreadable, using defaults: " + config.loadError());

        this.lang = new LocalizationManager(resources, config.language(), systemLocale);
        if (!lang.current().has("tab.combat")) GuiLog.warn("Language files for '" + lang.code() + "' could not be loaded");

        VisualTheme visual = VisualTheme.byId(config.visualTheme());
        if (visual == null) {
            GuiLog.warn("Unknown visual theme '" + config.visualTheme() + "', using dark");
            visual = VisualTheme.DARK;
        }
        this.themes = ThemeEngine.create(visual, config.accentTheme(), nanoClock, config.appearance());
        if (themes.accent().find(config.accentTheme()) == null) {
            GuiLog.warn("Unknown accent theme '" + config.accentTheme() + "', using " + themes.accent().current().id());
        }

        Path root = configDir.resolve("blossom");
        this.profiles = new ProfileStore(root.resolve("configs"));
        this.modulesFile = root.resolve("modules.properties");
        this.storedModules = readStoredModules();
    }

    // ---- services ----
    public GuiConfig config() { return config; }
    public Localization loc() { return lang.current(); }
    public LocalizationManager language() { return lang; }
    public ThemeEngine themes() { return themes; }
    public VisualThemeManager visualThemes() { return themes.visual(); }
    public AccentThemeManager accentThemes() { return themes.accent(); }
    public ModuleRegistry modules() { return modules; }
    public SearchState search() { return search; }
    public KeyEdge menuKeyEdge() { return menuKeyEdge; }
    public PlayerInfo player() { return player; }

    // ---- GUI-level settings (persisted at once) ----
    public int menuKey() { return config.menuKey(); }

    public boolean setMenuKey(int key) {
        if (!GuiConfig.isBindableKey(key)) return false;
        config.setMenuKey(key);
        saveConfig();
        return true;
    }

    public void setLanguage(String code) {
        if (lang.set(code)) {
            config.setLanguage(code);
            saveConfig();
        }
    }

    public void setVisualTheme(VisualTheme theme) {
        if (themes.visual().set(theme)) {
            config.setVisualTheme(theme.id());
            saveConfig();
        }
    }

    public void setAccentTheme(String id) {
        if (themes.accent().set(id)) {
            config.setAccentTheme(id);
            saveConfig();
        }
    }

    // ---- Appearance (applied at once through ThemeEngine/UiFrame, written debounced) ----
    public Appearance appearance() { return config.appearance(); }

    public void setAnimationSpeed(float v) { if (config.appearance().setAnimationSpeed(v)) appearanceChanged(); }

    public void setPanelOpacity(float v) { if (config.appearance().setPanelOpacity(v)) appearanceChanged(); }

    public void setCornerRadius(float v) { if (config.appearance().setCornerRadius(v)) appearanceChanged(); }

    private void appearanceChanged() {
        configDirty = true;
        lastConfigChangeMillis = millis.getAsLong();
    }

    // ---- UID (shown in the player card; set with the .uid chat command) ----
    /** @return the UID or {@link GuiConfig#UID_UNSET} */
    public int uid() { return config.uid(); }

    public boolean setUid(int uid) {
        if (!config.setUid(uid)) return false;
        saveConfig();
        return true;
    }

    public void setLastTab(String id) {
        if (id.equals(config.lastTab())) return;
        config.setLastTab(id);
        saveConfig();
    }

    private void saveConfig() {
        try {
            config.save();
        } catch (IOException | RuntimeException e) {
            GuiLog.warn("Could not save GUI config: " + e);
        }
    }

    // ---- modules ----
    /** Registers a module and applies its stored state (enabled flag, settings) from the last session. */
    public void registerModule(ModuleDescriptor module) {
        modules.register(module);
        applyModuleState(module, storedModules.enabled(), storedModules.settings());
    }

    /** Call after any change of an enabled flag or setting value; the state is written shortly after. */
    public void modulesChanged() {
        modulesDirty = true;
        lastChangeMillis = millis.getAsLong();
    }

    /** Writes pending module state if the last change is older than the debounce delay. Call every frame. */
    public void tickAutosave() {
        long now = millis.getAsLong();
        if (configDirty && now - lastConfigChangeMillis >= CONFIG_DELAY_MS) flush();
        else if (modulesDirty && now - lastChangeMillis >= AUTOSAVE_DELAY_MS) flush();
    }

    /** Writes pending module state now (screen closed, client stopping). */
    public void flush() {
        if (configDirty) {
            configDirty = false;
            saveConfig();
        }
        if (!modulesDirty) return;
        modulesDirty = false;
        ProfileData snapshot = captureModules();
        try {
            AtomicFiles.writeProperties(modulesFile, ProfileCodec.encode(snapshot), "Blossom Client module state");
            storedModules = snapshot;
        } catch (IOException | RuntimeException e) {
            modulesDirty = true;   // retry on the next tick
            lastChangeMillis = millis.getAsLong();
            GuiLog.warn("Could not save module state: " + e);
        }
    }

    private ProfileData readStoredModules() {
        ProfileData empty = new ProfileData(null, null, null, null, null, Map.of(), Map.of(), 0);
        if (!Files.isRegularFile(modulesFile)) return empty;
        try (Reader r = new InputStreamReader(Files.newInputStream(modulesFile), StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            return ProfileCodec.decode(p);
        } catch (IOException | IllegalArgumentException | ProfileException e) {
            GuiLog.warn("Module state file unreadable, starting from defaults: " + e);
            return empty;
        }
    }

    /** Module part of the state: registered modules overlay the stored entries of modules not registered (yet). */
    private ProfileData captureModules() {
        Map<String, Boolean> enabled = new LinkedHashMap<>(storedModules.enabled());
        Map<String, Map<String, String>> settings = new LinkedHashMap<>(storedModules.settings());
        for (ModuleDescriptor m : modules.all()) {
            enabled.put(m.id(), m.enabled());
            if (!m.settings().isEmpty()) {
                Map<String, String> values = new LinkedHashMap<>();
                for (Setting<?> s : m.settings()) values.put(s.id(), s.serialize());
                settings.put(m.id(), values);
            }
        }
        return new ProfileData(null, null, null, null, null, enabled, settings, 0);
    }

    /** @return number of stored values that were invalid and skipped */
    private int applyModuleState(ModuleDescriptor m, Map<String, Boolean> enabled, Map<String, Map<String, String>> settings) {
        int skipped = 0;
        Boolean e = enabled.get(m.id());
        if (e != null) m.setEnabled(e);
        Map<String, String> values = settings.get(m.id());
        if (values != null) {
            for (Map.Entry<String, String> v : values.entrySet()) {
                Setting<?> target = null;
                for (Setting<?> s : m.settings()) if (s.id().equals(v.getKey())) { target = s; break; }
                if (target == null || !target.deserialize(v.getValue())) skipped++;
            }
        }
        return skipped;
    }

    // ---- named configs ----
    public List<ProfileStore.Entry> listConfigs() { return profiles.list(); }

    /** Everything a config stores, from the live state (themes, language, menu key, tab, panel opacity, corner radius, modules). */
    public ProfileData capture() {
        ProfileData m = captureModules();
        return new ProfileData(themes.visual().current().id(), themes.accent().current().id(), lang.code(),
            config.menuKey(), config.lastTab(), m.enabled(), m.settings(), 0,
            config.appearance().panelOpacity(), config.appearance().cornerRadius());
    }

    public Outcome createConfig(String rawName) {
        ConfigName.Result r = ConfigName.validate(rawName);
        if (!r.ok()) return new Outcome(false, r.errorKey(), "");
        if (profiles.exists(r.name())) return new Outcome(false, "config.err.exists", r.name());
        return write(r.name());
    }

    /** Overwrites an existing config with the current state. */
    public Outcome saveConfigAs(String name) {
        ConfigName.Result r = ConfigName.validate(name);
        if (!r.ok()) return new Outcome(false, r.errorKey(), "");
        return write(r.name());
    }

    private Outcome write(String name) {
        try {
            profiles.save(name, ProfileCodec.encode(capture()));
            return new Outcome(true, "config.ok.saved", name);
        } catch (ProfileException e) {
            return new Outcome(false, e.messageKey(), e.detail());
        }
    }

    public Outcome loadConfig(String name) {
        ProfileData d;
        try {
            d = profiles.load(name);
        } catch (ProfileException e) {
            return new Outcome(false, e.messageKey(), e.detail().isEmpty() ? name : e.detail());
        }
        int skipped = d.ignored();
        if (d.visualTheme() != null) {
            VisualTheme v = VisualTheme.byId(d.visualTheme());
            if (v != null) setVisualTheme(v); else skipped++;
        }
        if (d.accentTheme() != null) {
            if (themes.accent().find(d.accentTheme()) != null) setAccentTheme(d.accentTheme()); else skipped++;
        }
        if (d.language() != null) {
            if (d.language().equals(Localization.AUTO)) skipped++;
            else if (Localization.SUPPORTED.contains(d.language())) setLanguage(d.language());
            else skipped++;
        }
        if (d.menuKey() != null) {
            if (!setMenuKey(d.menuKey())) skipped++;
        }
        if (d.lastTab() != null) setLastTab(d.lastTab());
        if (d.panelOpacity() != null) setPanelOpacity(d.panelOpacity());   // clamped to 40..100 % and snapped by Appearance
        if (d.cornerRadius() != null) setCornerRadius(d.cornerRadius());   // clamped to 0..200 %
        for (ModuleDescriptor m : modules.all()) skipped += applyModuleState(m, d.enabled(), d.settings());
        modulesChanged();
        flush();
        return skipped == 0 ? new Outcome(true, "config.ok.loaded", name)
            : new Outcome(true, "config.ok.loaded_partial", name + " (" + skipped + ")");
    }

    public Outcome deleteConfig(String name) {
        try {
            profiles.delete(name);
            return new Outcome(true, "config.ok.deleted", name);
        } catch (ProfileException e) {
            return new Outcome(false, e.messageKey(), e.detail());
        }
    }

    /** Test seam: a map snapshot of module id -> enabled. */
    public Map<String, Boolean> enabledSnapshot() {
        Map<String, Boolean> out = new HashMap<>();
        for (ModuleDescriptor m : modules.all()) out.put(m.id(), m.enabled());
        return out;
    }
}
