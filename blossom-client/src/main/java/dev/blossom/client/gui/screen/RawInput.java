package dev.blossom.client.gui.screen;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * Polled keyboard/mouse state straight from GLFW. The only place that needs the window handle
 * ({@code Window.getHandle()}, not re-verified against the 1.21.11 jar); everything else goes through here.
 */
public final class RawInput {
    private RawInput() {}

    private static long handle() { return MinecraftClient.getInstance().getWindow().getHandle(); }

    public static boolean keyDown(int glfwKey) {
        try {
            return GLFW.glfwGetKey(handle(), glfwKey) == GLFW.GLFW_PRESS;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean leftMouseDown() {
        try {
            return GLFW.glfwGetMouseButton(handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
