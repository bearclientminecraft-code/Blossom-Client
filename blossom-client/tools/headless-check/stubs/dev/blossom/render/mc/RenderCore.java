package dev.blossom.render.mc;
import dev.blossom.render.core.AnimationRenderer;
public final class RenderCore {
    private static final RenderCore I = new RenderCore(); private final Render2D r = new Render2D(); private final TextRenderer t = new TextRenderer(); private final AnimationRenderer a = new AnimationRenderer();
    public static RenderCore init() { return I; } public static RenderCore get() { return I; }
    public Render2D render2d() { return r; } public TextRenderer text() { return t; } public AnimationRenderer animation() { return a; }
}
