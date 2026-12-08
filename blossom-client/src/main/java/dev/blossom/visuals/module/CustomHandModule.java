package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

import java.util.List;

/**
 * Custom Hand: position (X outward from the screen center, Y up, Z toward the camera) and size of each first-person
 * hand. "Together" mode uses the right hand values for both hands (mirrored). Values can be typed in the menu or
 * dragged with the left mouse button while the chat is open ({@link dev.blossom.visuals.hand.HandEditor}).
 * The rendered hand follows the values with a spring, and tilts and lifts slightly while it is being dragged.
 */
public final class CustomHandModule {
    /** Where the vanilla item sits for the right arm (applyEquipOffset); used as the pivot for scaling. */
    private static final float PIVOT_X = 0.56f, PIVOT_Y = -0.52f, PIVOT_Z = -0.72f;

    public final ModeSetting mode = new ModeSetting("mode", "visuals.hand.mode", List.of(
        new ModeSetting.Option("together", "visuals.hand.mode.together"),
        new ModeSetting.Option("separate", "visuals.hand.mode.separate")), "together");
    public final BooleanSetting editInChat = new BooleanSetting("edit_in_chat", "visuals.hand.edit_in_chat", true);
    public final NumberSetting rightX = pos("right_x", "visuals.hand.right_x");
    public final NumberSetting rightY = pos("right_y", "visuals.hand.right_y");
    public final NumberSetting rightZ = pos("right_z", "visuals.hand.right_z");
    public final NumberSetting rightScale = size("right_scale", "visuals.hand.right_scale");
    public final NumberSetting leftX = pos("left_x", "visuals.hand.left_x");
    public final NumberSetting leftY = pos("left_y", "visuals.hand.left_y");
    public final NumberSetting leftZ = pos("left_z", "visuals.hand.left_z");
    public final NumberSetting leftScale = size("left_scale", "visuals.hand.left_scale");

    public final Module module = new Module("custom_hand", "Custom Hand", "visuals.hand.desc", ModuleCategory.VISUAL,
        List.of(mode, editInChat, rightX, rightY, rightZ, rightScale, leftX, leftY, leftZ, leftScale), on -> {});

    /** Smoothed state per arm: x, y, z, scale, tilt, lift. Index 0 = right, 1 = left. */
    private final float[][] shown = {{0f, 0f, 0f, 1f, 0f, 0f}, {0f, 0f, 0f, 1f, 0f, 0f}};
    private final long[] lastNanos = {-1L, -1L};
    /** Set by the editor while dragging: per arm tilt target (degrees) and whether it is held. */
    private final float[] dragTilt = new float[2];
    private final boolean[] held = new boolean[2];

    private static NumberSetting pos(String id, String key) { return new NumberSetting(id, key, 0.0, -1.0, 1.0, 0.01); }

    private static NumberSetting size(String id, String key) { return new NumberSetting(id, key, 1.0, 0.3, 2.0, 0.01); }

    public boolean together() { return "together".equals(mode.get()); }

    /** Settings edited for the given arm (in Together mode both arms edit the right hand values). */
    public NumberSetting[] settingsFor(Arm arm) {
        boolean right = arm == Arm.RIGHT || together();
        return right ? new NumberSetting[] {rightX, rightY, rightZ, rightScale} : new NumberSetting[] {leftX, leftY, leftZ, leftScale};
    }

    /** Editor feedback: whether the arm is held and its tilt target in degrees (from the drag velocity). */
    public void setDrag(Arm arm, boolean isHeld, float tiltDeg) {
        int i = arm == Arm.RIGHT ? 0 : 1;
        held[i] = isHeld;
        dragTilt[i] = isHeld ? Math.max(-14f, Math.min(14f, tiltDeg)) : 0f;
    }

    /** Applied right after the first {@code matrices.push()} of HeldItemRenderer.renderFirstPersonItem. */
    public void apply(MatrixStack matrices, Arm arm) {
        boolean on = module.enabled();
        int i = arm == Arm.RIGHT ? 0 : 1;
        NumberSetting[] s = settingsFor(arm);
        float tx = on ? (float) s[0].value() : 0f, ty = on ? (float) s[1].value() : 0f, tz = on ? (float) s[2].value() : 0f;
        float ts = on ? (float) s[3].value() : 1f;
        float tTilt = on ? dragTilt[i] : 0f, tLift = on && held[i] ? 1f : 0f;

        long now = System.nanoTime();
        float dt = lastNanos[i] < 0 ? 1f : (float) Math.min(0.25, (now - lastNanos[i]) / 1e9);
        lastNanos[i] = now;
        float[] v = shown[i];
        float k = Common.approach(16f, dt), kt = Common.approach(10f, dt);
        v[0] += (tx - v[0]) * k;
        v[1] += (ty - v[1]) * k;
        v[2] += (tz - v[2]) * k;
        v[3] += (ts - v[3]) * k;
        v[4] += (tTilt - v[4]) * kt;
        v[5] += (tLift - v[5]) * kt;
        if (!on && Math.abs(v[0]) + Math.abs(v[1]) + Math.abs(v[2]) + Math.abs(v[3] - 1f) + Math.abs(v[4]) + v[5] < 1e-3f) return;

        float side = arm == Arm.RIGHT ? 1f : -1f;
        float scale = v[3] * (1f + 0.05f * v[5]);
        float px = PIVOT_X * side, py = PIVOT_Y, pz = PIVOT_Z;   // pivot in the already offset frame
        matrices.translate(v[0] * side, v[1] + 0.03f * v[5], v[2]);
        matrices.translate(px, py, pz);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(v[4] * side));
        matrices.scale(scale, scale, scale);
        matrices.translate(-px, -py, -pz);
    }
}
