package dev.blossom.client.gui.screen;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.client.gui.nav.TabRegistry;
import dev.blossom.client.gui.ui.PageRegistry;
import dev.blossom.client.gui.ui.UiCanvas;
import dev.blossom.client.gui.ui.UiFrame;
import dev.blossom.client.gui.view.MenuView;
import dev.blossom.render.mc.Render2D;
import dev.blossom.render.mc.RenderCore;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * The menu screen. It adapts Minecraft's Screen API to the component tree, resolves the theme and localization
 * once per frame, and closes the menu with the configured menu key.
 *
 * UNVERIFIED against the 1.21.11 jar (written from memory): Click / KeyInput / CharInput and their accessors
 * (INPUT overrides below), plus Screen.removed() and Screen.close(). They are the only version-sensitive lines.
 */
public final class BlossomMenuScreen extends Screen {
    private final GuiContext ctx;
    private final MenuView view;
    private final UiFrame frame;
    /** The menu key closes the menu only after it was released once since opening/rebinding (ignores key repeat). */
    private boolean menuKeyArmed;
    private int lastMenuKey;

    public BlossomMenuScreen(GuiContext ctx, TabRegistry tabs, PageRegistry pages) {
        super(Text.literal("Blossom Client"));
        this.ctx = ctx;
        RenderCore core = RenderCore.init();   // idempotent; does not depend on entrypoint order
        this.view = new MenuView(ctx, tabs, pages);
        this.frame = new UiFrame(new UiCanvas(core.render2d(), core.text()));
        this.lastMenuKey = ctx.menuKey();
        this.menuKeyArmed = !RawInput.keyDown(lastMenuKey);
    }

    @Override public boolean shouldPause() { return false; }

    /** No vanilla darkening/blur: the scene stays sharp so the glass panel blurs the real world. */
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        trackMenuKey();
        ctx.tickAutosave();
        Render2D r = RenderCore.get().render2d();
        r.begin(context);
        try {
            frame.update(mouseX, mouseY, ctx.themes().resolve(), ctx.loc());
            view.setViewport(width, height);
            view.render(frame);
        } finally {
            r.end();
        }
    }

    private void trackMenuKey() {
        int key = ctx.menuKey();
        if (key != lastMenuKey) {   // rebound in Settings: the held new key must not close the menu
            lastMenuKey = key;
            menuKeyArmed = false;
        }
        if (!menuKeyArmed && !RawInput.keyDown(key)) menuKeyArmed = true;
    }

    @Override
    public void removed() {
        ctx.flush();
        super.removed();
    }

    // ---- INPUT (version-sensitive, see class comment) ----
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (view.mouseClicked(click.x(), click.y(), click.button())) return true;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (view.mouseReleased(click.x(), click.y(), click.button())) return true;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (view.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        trackMenuKey();
        if (view.keyPressed(input.key(), input.scancode(), input.modifiers())) return true;
        if (input.key() == ctx.menuKey() && menuKeyArmed && !view.capturesKeys()) {
            ctx.menuKeyEdge().suppressUntilRelease();
            close();
            return true;
        }
        return super.keyPressed(input);   // Escape closes the screen unless a field consumed it
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (view.charTyped(input.codepoint())) return true;
        return super.charTyped(input);
    }
}
