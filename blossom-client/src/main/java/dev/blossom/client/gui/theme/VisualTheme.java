package dev.blossom.client.gui.theme;

/**
 * Global interface style (surfaces, text, borders, glass). Independent from the accent palette.
 * Values below are design choices of this client, not measured from any game.
 */
public enum VisualTheme {
    DARK("dark", "visual.dark", new VisualSurface(
        0xFF101014, 0xF2101014, 0x66101014, 0x10FFFFFF, 0x16FFFFFF, 0x1EFFFFFF, 0xB0000000,
        0x0EFFFFFF, 0x1AFFFFFF, 0x16FFFFFF, 0x12FFFFFF, 0x38000000,
        0xFFECECF2, 0xB8ECECF2, 0x70ECECF2,
        0x2AFFFFFF, 0xFFC2C2CC, 0xFFFF6B6B, 0xB0,
        0f, 1f)),
    LIGHT("light", "visual.light", new VisualSurface(
        0xFFF3F4F7, 0xF5F3F4F7, 0x66F3F4F7, 0x0C000000, 0x16000000, 0x26000000, 0x48000000,
        0xCCFFFFFF, 0xFFFFFFFF, 0x1C000000, 0x0E000000, 0x0C000000,
        0xFF17171C, 0xC017171C, 0x7817171C,
        0x3A000000, 0xFFFFFFFF, 0xFFC62828, 0x30,
        0f, 1f)),
    LIQUID_GLASS("liquid", "visual.liquid", new VisualSurface(
        0xFF16161E, 0x00101014, 0x9414141C, 0x14FFFFFF, 0x1EFFFFFF, 0x40FFFFFF, 0x98000000,
        0x16FFFFFF, 0x28FFFFFF, 0x30FFFFFF, 0x1CFFFFFF, 0x2A000000,
        0xFFF6F6FB, 0xC8F6F6FB, 0x7AF6F6FB,
        0x30FFFFFF, 0xFFD8D8E2, 0xFFFF7A7A, 0x98,
        1f, 1.35f));

    private final String id, nameKey;
    private final VisualSurface surface;

    VisualTheme(String id, String nameKey, VisualSurface surface) {
        this.id = id;
        this.nameKey = nameKey;
        this.surface = surface;
    }

    public String id() { return id; }
    public String nameKey() { return nameKey; }
    public VisualSurface surface() { return surface; }

    /** @return the theme, or null when the id is unknown. */
    public static VisualTheme byId(String id) {
        if (id == null) return null;
        for (VisualTheme t : values()) if (t.id.equalsIgnoreCase(id.trim())) return t;
        return null;
    }
}
