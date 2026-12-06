package dev.blossom.render.core;

public enum Quality {
    LOW(2, 0.5f), MEDIUM(3, 0.5f), HIGH(4, 0.5f);

    public final int maxBlurLevels;
    /** Resolution of the first blur level relative to the framebuffer. */
    public final float firstLevelScale;

    Quality(int maxBlurLevels, float firstLevelScale) {
        this.maxBlurLevels = maxBlurLevels;
        this.firstLevelScale = firstLevelScale;
    }

    public Quality next() { return values()[(ordinal() + 1) % values().length]; }
}
