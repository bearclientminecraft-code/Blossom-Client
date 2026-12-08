package dev.blossom.render.mc;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * The only place that talks to Fabric's world-render events. WorldRenderer itself is event-agnostic
 * (call flush() from anywhere that has a MatrixStack, a VertexConsumerProvider and the camera position).
 *
 * 1.21.11 (fabric-api 0.141): WorldRenderEvents moved to the {@code .world} sub-package, AFTER_TRANSLUCENT/LAST were
 * removed and WorldRenderContext has no camera() any more. END_MAIN is the last event of the main pass; the camera
 * position comes from the game renderer (Camera.getCameraPos(), yarn 1.21.11).
 * Extra passes ({@link WorldPasses}, the Visuals modules) run first, then the collected primitives are flushed.
 */
final class WorldHook {
    private WorldHook() {}

    static void register() {
        WorldRenderEvents.END_MAIN.register(ctx -> {
            WorldRenderer w = RenderCore.get().world();
            if (!w.hasPending() && WorldPasses.isEmpty()) return;
            if (ctx.consumers() == null) { w.discard(); return; }
            Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
            WorldPasses.run(ctx.matrices(), ctx.consumers(), cam);
            if (w.hasPending()) w.flush(ctx.matrices(), ctx.consumers(), cam);
        });
    }
}
