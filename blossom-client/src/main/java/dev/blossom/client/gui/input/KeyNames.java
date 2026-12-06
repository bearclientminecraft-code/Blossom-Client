package dev.blossom.client.gui.input;

/**
 * Display names for GLFW key codes (the numeric values are the fixed GLFW constants). Pure: no GLFW call,
 * so it works in the self-test. Unknown codes are shown as "Key N".
 */
public final class KeyNames {
    private KeyNames() {}

    public static String name(int key) {
        if (key >= 65 && key <= 90) return String.valueOf((char) key);          // A-Z
        if (key >= 48 && key <= 57) return String.valueOf((char) key);          // 0-9
        if (key >= 290 && key <= 314) return "F" + (key - 289);                 // F1-F25
        if (key >= 320 && key <= 329) return "Num " + (key - 320);              // KP_0-9
        return switch (key) {
            case 32 -> "Space";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 256 -> "Escape";
            case 257 -> "Enter";
            case 258 -> "Tab";
            case 259 -> "Backspace";
            case 260 -> "Insert";
            case 261 -> "Delete";
            case 262 -> "Right";
            case 263 -> "Left";
            case 264 -> "Down";
            case 265 -> "Up";
            case 266 -> "Page Up";
            case 267 -> "Page Down";
            case 268 -> "Home";
            case 269 -> "End";
            case 280 -> "Caps Lock";
            case 281 -> "Scroll Lock";
            case 282 -> "Num Lock";
            case 283 -> "Print Screen";
            case 284 -> "Pause";
            case 330 -> "Num .";
            case 331 -> "Num /";
            case 332 -> "Num *";
            case 333 -> "Num -";
            case 334 -> "Num +";
            case 335 -> "Num Enter";
            case 336 -> "Num =";
            case 340 -> "Left Shift";
            case 341 -> "Left Ctrl";
            case 342 -> "Left Alt";
            case 343 -> "Left Super";
            case 344 -> "Right Shift";
            case 345 -> "Right Ctrl";
            case 346 -> "Right Alt";
            case 347 -> "Right Super";
            case 348 -> "Menu";
            default -> "Key " + key;
        };
    }
}
