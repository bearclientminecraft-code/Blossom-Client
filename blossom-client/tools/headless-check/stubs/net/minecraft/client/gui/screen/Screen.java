package net.minecraft.client.gui.screen;
import net.minecraft.client.gui.*; import net.minecraft.client.input.*; import net.minecraft.text.Text;
public abstract class Screen {
    public int width, height;
    protected Screen(Text t) {}
    public boolean shouldPause() { return true; }
    public void renderBackground(DrawContext c, int x, int y, float d) {}
    public void render(DrawContext c, int x, int y, float d) {}
    public boolean mouseClicked(Click c, boolean b) { return false; }
    public boolean mouseReleased(Click c) { return false; }
    public boolean mouseScrolled(double a, double b, double c, double d) { return false; }
    public boolean keyPressed(KeyInput k) { return false; }
    public boolean charTyped(CharInput c) { return false; }
    public void removed() {} public void close() {}
}
