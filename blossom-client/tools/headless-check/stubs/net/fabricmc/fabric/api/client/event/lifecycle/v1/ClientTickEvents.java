package net.fabricmc.fabric.api.client.event.lifecycle.v1;
import net.minecraft.client.MinecraftClient;
public final class ClientTickEvents {
    public interface EndTick { void onEndTick(MinecraftClient c); }
    public interface Ev { void register(EndTick t); }
    public static final Ev END_CLIENT_TICK = t -> {};
}
