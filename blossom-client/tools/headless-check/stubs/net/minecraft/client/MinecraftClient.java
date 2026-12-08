package net.minecraft.client;
public class MinecraftClient {
    private static final MinecraftClient I = new MinecraftClient();
    private final net.minecraft.client.util.Window win = new net.minecraft.client.util.Window();
    public net.minecraft.client.gui.screen.Screen currentScreen; public Object world; public net.minecraft.client.network.ClientPlayerEntity player;
    public static MinecraftClient getInstance() { return I; }
    public net.minecraft.client.util.Window getWindow() { return win; }
    public net.minecraft.client.session.Session getSession() { return new net.minecraft.client.session.Session(); }
    public void send(Runnable r) { r.run(); } public void setScreen(net.minecraft.client.gui.screen.Screen s) {}
}
