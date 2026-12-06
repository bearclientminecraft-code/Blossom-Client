package net.fabricmc.fabric.api.client.command.v2;
public interface ClientCommandRegistrationCallback {
    interface Dispatcher { void register(ClientCommandManager.Lit l); }
    interface Ev { void register(ClientCommandRegistrationCallback cb); }
    Ev EVENT = cb -> {};
    void register(Dispatcher dispatcher, Object registryAccess);
}
