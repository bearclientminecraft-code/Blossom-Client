package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.render.mc.WorldLayers;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.VisualStyle;
import dev.blossom.visuals.render.FxClock;
import dev.blossom.visuals.render.FxGeometry;
import dev.blossom.visuals.render.FxVertex;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Block Overlay: replaces the vanilla block outline with an animated shader fill and a glowing outline, each in its
 * own style. The box glides from block to block and fades in/out instead of jumping.
 */
public final class BlockOverlayModule {
    public final BooleanSetting fill = new BooleanSetting("fill", "visuals.overlay.fill", true);
    public final ModeSetting fillStyle = VisualStyle.setting("fill_style", "visuals.overlay.fill_style", VisualStyle.ETHEREAL);
    public final BooleanSetting outline = new BooleanSetting("outline", "visuals.overlay.outline", true);
    public final ModeSetting outlineStyle = VisualStyle.setting("outline_style", "visuals.overlay.outline_style", VisualStyle.NEBULA);
    public final NumberSetting outlineWidth = new NumberSetting("outline_width", "visuals.overlay.outline_width", 1.0, 0.25, 3.0, 0.05);
    public final BooleanSetting themeSync = Common.themeSync();
    public final NumberSetting speed = Common.speed();
    public final NumberSetting opacity = Common.opacity(85);

    public final Module module = new Module("block_overlay", "Block Overlay", "visuals.overlay.desc", ModuleCategory.VISUAL,
        List.of(fill, fillStyle, outline, outlineStyle, outlineWidth, themeSync, speed, opacity), on -> {});

    private final FxClock clock = new FxClock();
    private double x0, y0, z0, x1, y1, z1;
    private boolean hasBox;
    private float visible;
    private long lastNanos = -1L;

    /** True while the vanilla outline must not be drawn. */
    public boolean hidesVanilla() { return module.enabled() && (fill.value() || outline.value()); }

    public void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d cam) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = lastNanos < 0 ? 0f : (float) Math.min(0.25, (now - lastNanos) / 1e9);
        lastNanos = now;

        Box target = hidesVanilla() ? target(mc) : null;
        if (target != null) {
            if (!hasBox || visible <= 0.01f) {
                set(target);
            } else {
                float k = Common.approach(22f, dt);
                x0 += (target.minX - x0) * k; y0 += (target.minY - y0) * k; z0 += (target.minZ - z0) * k;
                x1 += (target.maxX - x1) * k; y1 += (target.maxY - y1) * k; z1 += (target.maxZ - z1) * k;
            }
            hasBox = true;
            visible = Math.min(1f, visible + dt * 7f);
        } else {
            visible = Math.max(0f, visible - dt * 5f);
        }
        if (!hasBox || visible <= 0.001f || !module.enabled()) return;
        HookStatus.hit("overlay");

        float t = clock.advance(speed.value());
        float alpha = (float) (opacity.value() / 100.0) * (1f - (1f - visible) * (1f - visible));
        if (alpha <= 0.002f) return;
        boolean sync = themeSync.value();
        int baseFlags = sync ? FxVertex.FLAG_THEME_SYNC : 0;
        float pad = 0.002f + (1f - visible) * 0.03f;   // grows slightly while fading in/out
        float bx0 = (float) (x0 - cam.x) - pad, by0 = (float) (y0 - cam.y) - pad, bz0 = (float) (z0 - cam.z) - pad;
        float bx1 = (float) (x1 - cam.x) + pad, by1 = (float) (y1 - cam.y) + pad, bz1 = (float) (z1 - cam.z) + pad;
        Matrix4f m = matrices.peek().getPositionMatrix();
        var vc = consumers.getBuffer(WorldLayers.WORLD_FX);

        if (fill.value()) {
            VisualStyle s = VisualStyle.of(fillStyle);
            int[] c = s.colors(sync);
            FxGeometry.boxFaces(vc, m, bx0, by0, bz0, bx1, by1, bz1,
                new FxVertex.Params(c[1], alpha, t, 1f, c[0], c[2], baseFlags, s.ordinal()));
        }
        if (outline.value()) {
            VisualStyle s = VisualStyle.of(outlineStyle);
            int[] c = s.colors(sync);
            FxGeometry.boxOutline(vc, m, bx0, by0, bz0, bx1, by1, bz1, 0.012f * (float) outlineWidth.value(),
                new FxVertex.Params(c[1], alpha, t, 1f, c[0], c[2], baseFlags | FxVertex.FLAG_OUTLINE, s.ordinal()));
        }
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(WorldLayers.WORLD_FX);
    }

    private void set(Box b) {
        x0 = b.minX; y0 = b.minY; z0 = b.minZ;
        x1 = b.maxX; y1 = b.maxY; z1 = b.maxZ;
    }

    /** Outline box of the block under the crosshair, in world coordinates, or null. */
    private static Box target(MinecraftClient mc) {
        if (mc.world == null || mc.options.hudHidden) return null;
        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = bh.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) return null;
        Entity viewer = mc.getCameraEntity();
        VoxelShape shape = state.getOutlineShape(mc.world, pos, viewer == null ? ShapeContext.absent() : ShapeContext.of(viewer));
        if (shape.isEmpty()) return null;
        return shape.getBoundingBox().offset(pos);
    }
}
