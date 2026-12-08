package net.minecraft.client.network;
public class ClientPlayerEntity {
    public static final java.util.List<String> SENT = new java.util.ArrayList<>();
    public void sendMessage(net.minecraft.text.Text message, boolean overlay) { SENT.add("msg"); }
}
