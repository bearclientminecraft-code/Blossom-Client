package dev.blossom.render.core;

/** Simple shelf rectangle packer for glyph atlas pages. */
public final class ShelfPacker {
    private final int width, height, pad;
    private int cursorX, shelfY, shelfH;

    public ShelfPacker(int width, int height, int pad) {
        this.width = width;
        this.height = height;
        this.pad = pad;
        this.cursorX = pad;
        this.shelfY = pad;
    }

    /** Places a w*h rect. Writes x,y to out[0], out[1]. Returns false if it does not fit on this page. */
    public boolean pack(int w, int h, int[] out) {
        if (w + 2 * pad > width || h + 2 * pad > height) return false;
        if (cursorX + w + pad > width) {
            shelfY += shelfH + pad;
            cursorX = pad;
            shelfH = 0;
        }
        if (shelfY + h + pad > height) return false;
        out[0] = cursorX;
        out[1] = shelfY;
        cursorX += w + pad;
        if (h > shelfH) shelfH = h;
        return true;
    }
}
