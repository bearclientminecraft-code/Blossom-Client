package dev.blossom.render.mc;

import dev.blossom.render.core.AnimationRenderer;
import dev.blossom.render.core.RenderSettings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;

import java.lang.ref.WeakReference;

/**
 * Entry point and owner of every render component. Create with {@link #init()} from the client
 * initializer, release with {@link #shutdown()}. GUI rendering (Render2D) and world rendering
 * (WorldRenderer) are separate subsystems that share only settings and resource tracking.
 */
public final class RenderCore {
    private static RenderCore instance;

    private final RenderSettings settings = new RenderSettings();
    private final RenderResourceManager resources = new RenderResourceManager();
    private final AnimationRenderer animation = new AnimationRenderer();
    private final ShapeRenderer shapes = new ShapeRenderer(this);
    private final GradientRenderer gradients = new GradientRenderer();
    private final ShadowRenderer shadows = new ShadowRenderer(this);
    private final TextureRenderer textures = new TextureRenderer();
    private final TextRenderer text = new TextRenderer(this);
    private final BlurRenderer blur = new BlurRenderer(this);
    private final WorldRenderer world = new WorldRenderer();
    private final Render2D render2d = new Render2D(this);

    private WeakReference<DrawContext> lastContext = new WeakReference<>(null);
    private long frameId;
    private long frameStartNanos;

    private RenderCore() {}

    public static synchronized RenderCore init() {
        if (instance == null) {
            BlossomPipelines.init();
            instance = new RenderCore();
            BlossomLog.LOG.info("RenderCore initialized");
        }
        return instance;
    }

    public static RenderCore get() {
        if (instance == null) throw new IllegalStateException("RenderCore.init() has not been called");
        return instance;
    }

    public static synchronized void shutdown() {
        if (instance == null) return;
        instance.blur.close();
        instance.resources.close();
        GpuCompat.closeSamplers();
        instance = null;
        BlossomLog.LOG.info("RenderCore shut down");
    }

    // ---- frame tracking ----
    /**
     * A new frame starts when a different DrawContext is seen, or when more than 4 ms passed since the
     * frame started. The frame id only keys per-frame caches (blur, animation sweeps, atlas eviction);
     * a false "new frame" costs at most one extra blur computation.
     */
    void beginFrame(DrawContext ctx) {
        long now = System.nanoTime();
        if (lastContext.get() == ctx && now - frameStartNanos < 4_000_000L) return;
        lastContext = new WeakReference<>(ctx);
        frameStartNanos = now;
        frameId++;
        animation.beginFrame(now, frameId);
        text.beginFrame(frameId);
        Window w = MinecraftClient.getInstance().getWindow();
        resources.checkResize(w.getFramebufferWidth(), w.getFramebufferHeight(), w.getScaleFactor());
    }

    public long frameId() { return frameId; }

    /** Monotonic nanoseconds of the current frame start, for animation math. */
    public long frameNanos() { return frameStartNanos; }

    // ---- components ----
    public RenderSettings settings() { return settings; }
    public RenderResourceManager resources() { return resources; }
    public AnimationRenderer animation() { return animation; }
    public Render2D render2d() { return render2d; }
    public ShapeRenderer shapes() { return shapes; }
    public GradientRenderer gradients() { return gradients; }
    public ShadowRenderer shadows() { return shadows; }
    public TextureRenderer textures() { return textures; }
    public TextRenderer text() { return text; }
    public BlurRenderer blur() { return blur; }
    public WorldRenderer world() { return world; }
}
