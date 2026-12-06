package net.fabricmc.fabric.api.client.event.lifecycle.v1;
import net.minecraft.client.MinecraftClient;
public final class ClientLifecycleEvents {
    public interface Stopping { void onClientStopping(MinecraftClient c); }
    public interface Ev { void register(Stopping t); }
    public static final Ev CLIENT_STOPPING = t -> {};
}
