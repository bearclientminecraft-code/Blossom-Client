package dev.blossom.render.mc;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.blossom.render.core.BlurPlan;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

/**
 * Dual-Kawase blur of the main framebuffer, computed at most once per frame on first request and
 * cached. Level framebuffers and uniform buffers are created once and rebuilt only when framebuffer
 * size, quality or radius changes. The result (level 0, half resolution, bilinear) is sampled by
 * glass shapes with screen-space UVs.
 */
public final class BlurRenderer implements AutoCloseable {
    private static final String UNIFORM = "BlurInfo";

    private final RenderCore core;
    private Framebuffer[] levels = new Framebuffer[0];
    private int[] levelW = new int[0], levelH = new int[0];
    private GpuBuffer[] down = new GpuBuffer[0], up = new GpuBuffer[0];
    private int builtW = -1, builtH = -1, builtRevision = -1;
    private long doneFrame = -1;
    private GpuTextureView result;

    BlurRenderer(RenderCore core) { this.core = core; }

    /** Blurred scene texture for this frame, or null when blur is disabled or the framebuffer is unusable. */
    public GpuTextureView ensure() {
        if (!core.settings().blur()) return null;
        long frame = core.frameId();
        if (doneFrame == frame) return result;
        RenderSystem.assertOnRenderThread();

        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        if (main.textureWidth < 4 || main.textureHeight < 4) return null;

        BlurPlan plan = BlurPlan.of(core.settings().quality(), core.settings().blurRadius());
        if (main.textureWidth != builtW || main.textureHeight != builtH || core.settings().revision() != builtRevision) {
            rebuild(main.textureWidth, main.textureHeight, plan);
            builtRevision = core.settings().revision();
        }

        GpuTextureView src = GpuCompat.colorView(main);
        for (int i = 0; i < levels.length; i++) {
            run(BlossomPipelines.BLUR_DOWN, "blossom blur down " + i, levels[i], src, down[i]);
            src = GpuCompat.colorView(levels[i]);
        }
        for (int i = levels.length - 1; i >= 1; i--) {
            run(BlossomPipelines.BLUR_UP, "blossom blur up " + i, levels[i - 1], GpuCompat.colorView(levels[i]), up[i]);
        }
        doneFrame = frame;
        result = GpuCompat.colorView(levels[0]);
        return result;
    }

    public int levelCount() { return levels.length; }

    /** Render passes executed when the blur is (re)computed: one down per level, one up per level but the first. */
    public int passesPerFrame() { return levels.length == 0 ? 0 : levels.length * 2 - 1; }

    private void run(RenderPipeline pipeline, String label, Framebuffer dst, GpuTextureView src, GpuBuffer ubo) {
        try (RenderPass pass = GpuCompat.beginPass(label, dst)) {
            pass.setPipeline(pipeline);
            GpuCompat.bindTexture(pass, "InSampler", src, GpuCompat.linearSampler());
            GpuCompat.setUniform(pass, UNIFORM, ubo);
            pass.draw(0, 3);
        }
    }

    private void rebuild(int w, int h, BlurPlan plan) {
        releaseGpu();
        int n = plan.levels();
        levels = new Framebuffer[n];
        levelW = new int[n];
        levelH = new int[n];
        down = new GpuBuffer[n];
        up = new GpuBuffer[n];
        for (int i = 0; i < n; i++) {
            levelW[i] = Math.max(1, w >> (i + 1));
            levelH[i] = Math.max(1, h >> (i + 1));
            levels[i] = GpuCompat.newFramebuffer("blossom_blur_" + i, levelW[i], levelH[i]);
            int srcW = i == 0 ? w : levelW[i - 1], srcH = i == 0 ? h : levelH[i - 1];
            down[i] = GpuCompat.createUniform("blossom blur down " + i, 0.5f / srcW, 0.5f / srcH, plan.offset(), 0f);
        }
        for (int i = 1; i < n; i++) {
            up[i] = GpuCompat.createUniform("blossom blur up " + i, 0.5f / levelW[i], 0.5f / levelH[i], plan.offset(), 0f);
        }
        builtW = w;
        builtH = h;
        doneFrame = -1;
        core.resources().track("blur", this);
    }

    private void releaseGpu() {
        for (Framebuffer f : levels) if (f != null) f.delete();
        for (GpuBuffer b : down) if (b != null) b.close();
        for (GpuBuffer b : up) if (b != null) b.close();
        levels = new Framebuffer[0];
        down = new GpuBuffer[0];
        up = new GpuBuffer[0];
        result = null;
    }

    @Override
    public void close() {
        releaseGpu();
        builtW = builtH = -1;
    }
}
