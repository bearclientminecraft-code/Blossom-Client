package dev.blossom.render.mc;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

/**
 * The only place that talks to Fabric's world-render events. WorldRenderer itself is event-agnostic
 * (call flush() from anywhere that has a MatrixStack, a VertexConsumerProvider and the camera position).
 */
final class WorldHook {
    private WorldHook() {}

    static void register() {
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(ctx -> {
            WorldRenderer w = RenderCore.get().world();
            if (!w.hasPending()) return;
            if (ctx.consumers() == null) { w.discard(); return; }
            w.flush(ctx.matrices(), ctx.consumers(),
                MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos());
        });
    }
}
