package dev.blossom.client.gui.module.setting;

import dev.blossom.client.gui.config.GuiConfig;

/**
 * A keyboard bind (GLFW key code) or "none". The GUI edits it through the bind popup of the module list
 * (click the row, click the key, press any key). Pure: no Minecraft or GLFW call; the module logic polls
 * {@code RawInput.keyDown(setting.key())} while {@link #bound()}.
 *
 * <p>Stored form: the decimal GLFW key code, or {@code none}. For configs written when Activate Key was a letter
 * list, a single letter A-Z is still accepted on load (its GLFW code equals its upper-case ASCII value).
 */
public final class KeySetting extends Setting<Integer> {
    /** "Not bound". Never a valid GLFW key code, so it cannot be confused with a real key. */
    public static final int NONE = -1;
    private static final String NONE_TEXT = "none";

    private final int def;
    private int key;

    /** @param defaultKey a bindable GLFW key code (32..348 except Escape) or {@link #NONE} */
    public KeySetting(String id, String nameKey, int defaultKey) {
        super(id, nameKey);
        if (defaultKey != NONE && !isBindable(defaultKey)) throw new IllegalArgumentException("not a bindable key: " + defaultKey);
        this.def = defaultKey;
        this.key = defaultKey;
    }

    /** Same rule as the menu key: Escape is reserved (it cancels the capture), keys below Space and above Menu do not exist. */
    public static boolean isBindable(int glfwKey) { return GuiConfig.isBindableKey(glfwKey); }

    @Override public Integer get() { return key; }
    public int key() { return key; }
    public boolean bound() { return key != NONE; }

    /** @return false (value unchanged) when the key is not bindable */
    public boolean set(int glfwKey) {
        if (!isBindable(glfwKey)) return false;
        key = glfwKey;
        return true;
    }

    public void clear() { key = NONE; }

    @Override public String serialize() { return key == NONE ? NONE_TEXT : Integer.toString(key); }

    @Override
    public boolean deserialize(String text) {
        if (text == null) return false;
        String s = text.trim();
        if (NONE_TEXT.equals(s)) { key = NONE; return true; }
        if (s.length() == 1) {
            char ch = s.charAt(0);
            if (ch >= 'A' && ch <= 'Z') { key = ch; return true; }   // legacy Activate Key letter
        }
        try {
            int parsed = Integer.parseInt(s);
            if (!isBindable(parsed)) return false;
            key = parsed;
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override public void reset() { key = def; }
}
