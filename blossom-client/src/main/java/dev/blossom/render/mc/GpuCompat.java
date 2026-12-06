package dev.blossom.render.mc;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gl.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Every call into the version-sensitive GPU abstraction lives here (or in BlossomPipelines /
 * WorldLayers / WorldHook / GlyphAtlas). Signatures were checked structurally against the 1.21.11
 * client jar (obfuscated names, shapes confirmed); yarn names are still unverified, see docs/VERIFY.md.
 */
public final class GpuCompat {
    private GpuCompat() {}

    private static GpuSampler linear, nearest;

    /** Bilinear clamp-to-edge sampler, created once. Closed by {@link #closeSamplers()}. */
    public static GpuSampler linearSampler() {
        if (linear == null) linear = create(FilterMode.LINEAR);
        return linear;
    }

    public static GpuSampler nearestSampler() {
        if (nearest == null) nearest = create(FilterMode.NEAREST);
        return nearest;
    }

    private static GpuSampler create(FilterMode f) {
        return RenderSystem.getDevice().createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, f, f, 1, OptionalDouble.empty());
    }

    public static void closeSamplers() {
        if (linear != null) { linear.close(); linear = null; }
        if (nearest != null) { nearest.close(); nearest = null; }
    }

    public static Framebuffer newFramebuffer(String name, int w, int h) { return new SimpleFramebuffer(name, w, h, false); }

    public static GpuTextureView colorView(Framebuffer fb) { return fb.getColorAttachmentView(); }

    /** Texture in slot Sampler0 only. */
    public static TextureSetup textureSetup(GpuTextureView v, GpuSampler s) { return TextureSetup.of(v, s); }

    public static RenderPass beginPass(String label, Framebuffer target) {
        return RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass(() -> label, target.getColorAttachmentView(), OptionalInt.empty());
    }

    public static void bindTexture(RenderPass pass, String name, GpuTextureView view, GpuSampler sampler) {
        pass.bindTexture(name, view, sampler);
    }

    /** std140 uniform block of 4 floats (16 bytes). */
    public static GpuBuffer createUniform(String label, float a, float b, float c, float d) {
        ByteBuffer buf = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        buf.putFloat(a).putFloat(b).putFloat(c).putFloat(d).flip();
        return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM, buf);
    }

    public static void setUniform(RenderPass pass, String name, GpuBuffer buffer) { pass.setUniform(name, buffer); }

    /** Needs the access widener for DrawContext#state (package-private in 1.21.11). */
    public static void addElement(DrawContext ctx, SimpleGuiElementRenderState state) { ctx.state.addSimpleElement(state); }
}
