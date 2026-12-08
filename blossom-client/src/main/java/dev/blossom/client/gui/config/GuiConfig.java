package dev.blossom.client.gui.config;

import dev.blossom.client.gui.profile.AtomicFiles;
import dev.blossom.client.gui.theme.Appearance;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * GUI state persisted between sessions (UTF-8 .properties): language, Visual Theme, Accent Theme, menu key, last tab, the user's UID
 * and the Appearance values (animation speed, panel opacity, corner radius). A broken or missing file yields defaults; invalid single values fall back individually.
 */
public final class GuiConfig {
    public static final int DEFAULT_MENU_KEY = 344;   // GLFW_KEY_RIGHT_SHIFT
    public static final String DEFAULT_VISUAL = "dark";
    public static final String DEFAULT_ACCENT = "blossom";
    /** The user's UID shown in the player card (set with {@code .uid <number>}); -1 = not set (0 is a real value). */
    public static final int UID_UNSET = -1, UID_MAX = 999_999_999;

    private final Path file;
    private String language = "auto";
    private String lastTab = "";
    private String visualTheme = DEFAULT_VISUAL;
    private String accentTheme = DEFAULT_ACCENT;
    private int menuKey = DEFAULT_MENU_KEY;
    private int uid = UID_UNSET;
    private final Appearance appearance = new Appearance();
    private String loadError;

    public GuiConfig(Path file) { this.file = file; }

    public static GuiConfig load(Path file) {
        GuiConfig c = new GuiConfig(file);
        if (!Files.isRegularFile(file)) return c;
        Properties p = new Properties();
        try (Reader r = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
            p.load(r);
            c.language = p.getProperty("language", "auto").trim();
            c.lastTab = p.getProperty("lastTab", "").trim();
            c.visualTheme = p.getProperty("visualTheme", DEFAULT_VISUAL).trim();
            c.accentTheme = p.getProperty("accentTheme", DEFAULT_ACCENT).trim();
            c.appearance.setAnimationSpeed(Appearance.parse(p.getProperty("animationSpeed"), Appearance.SPEED_DEFAULT));
            c.appearance.setPanelOpacity(Appearance.parse(p.getProperty("panelOpacity"), Appearance.OPACITY_DEFAULT));
            c.appearance.setCornerRadius(Appearance.parse(p.getProperty("cornerRadius"), Appearance.CORNER_DEFAULT));
            String raw = p.getProperty("uid");
            if (raw != null) {
                try {
                    int u = Integer.parseInt(raw.trim());
                    if (isValidUid(u)) c.uid = u;
                } catch (NumberFormatException ignored) {
                    // keep "not set"
                }
            }
            String mk = p.getProperty("menuKey");
            if (mk != null) {
                try {
                    int k = Integer.parseInt(mk.trim());
                    if (isBindableKey(k)) c.menuKey = k;
                } catch (NumberFormatException ignored) {
                    // keep the default key
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            c.loadError = e.toString();
        }
        return c;
    }

    /** GLFW key codes that can be assigned to the menu: printable/function/modifier keys, not Escape (cancels binding). */
    public static boolean isBindableKey(int key) { return key >= 32 && key <= 348 && key != 256; }

    public static boolean isValidUid(int uid) { return uid >= 0 && uid <= UID_MAX; }

    public String language() { return language; }
    public String lastTab() { return lastTab; }
    public String visualTheme() { return visualTheme; }
    public String accentTheme() { return accentTheme; }
    public int menuKey() { return menuKey; }
    /** The UID typed with {@code .uid}, or {@link #UID_UNSET}. */
    public int uid() { return uid; }
    /** Animation speed, panel opacity and corner radius; the single copy the theme engine reads. */
    public Appearance appearance() { return appearance; }
    /** Non-null when the file existed but could not be read; defaults are in use. */
    public String loadError() { return loadError; }

    public void setLanguage(String v) { this.language = v == null ? "auto" : v.trim(); }
    public void setLastTab(String v) { this.lastTab = v == null ? "" : v.trim(); }
    public void setVisualTheme(String v) { this.visualTheme = v == null || v.isBlank() ? DEFAULT_VISUAL : v.trim(); }
    public void setAccentTheme(String v) { this.accentTheme = v == null || v.isBlank() ? DEFAULT_ACCENT : v.trim(); }
    public void setMenuKey(int key) { if (isBindableKey(key)) this.menuKey = key; }
    public boolean setUid(int v) {
        if (!isValidUid(v)) return false;
        this.uid = v;
        return true;
    }

    public void save() throws IOException {
        Properties p = new Properties();
        p.setProperty("language", language);
        p.setProperty("lastTab", lastTab);
        p.setProperty("visualTheme", visualTheme);
        p.setProperty("accentTheme", accentTheme);
        p.setProperty("menuKey", Integer.toString(menuKey));
        if (uid != UID_UNSET) p.setProperty("uid", Integer.toString(uid));
        p.setProperty("animationSpeed", Float.toString(appearance.animationSpeed()));
        p.setProperty("panelOpacity", Float.toString(appearance.panelOpacity()));
        p.setProperty("cornerRadius", Float.toString(appearance.cornerRadius()));
        AtomicFiles.writeProperties(file, p, "Blossom Client GUI");
    }
}
