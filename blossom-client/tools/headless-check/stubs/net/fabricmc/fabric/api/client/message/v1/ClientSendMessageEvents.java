package net.fabricmc.fabric.api.client.message.v1;
public final class ClientSendMessageEvents {
    public interface AllowChat { boolean allowSendChatMessage(String message); }
    public interface Ev { void register(AllowChat c); }
    public static final Ev ALLOW_CHAT = c -> {};
}
