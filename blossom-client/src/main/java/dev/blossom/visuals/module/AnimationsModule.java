package dev.blossom.visuals.module;

import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.view.MenuAnimation;
import dev.blossom.render.core.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;

import java.util.ArrayList;
import java.util.List;

/**
 * Animations: open/close style of the Blossom menu, sliding chat input, new chat lines that glide in, F3 screen that
 * slides in, and a smooth camera pull-back when switching to third person (F5). Speed 0 turns every animation off.
 *
 * Overlays (chat screen, F3) have no open/close event that is stable across versions; they count as "just opened" when
 * their render method was not called for more than {@link #REOPEN_GAP_NANOS}.
 */
public final class AnimationsModule {
    private static final long REOPEN_GAP_NANOS = 150_000_000L;

    public final ModeSetting menuStyle = menuStyleSetting();
    public final BooleanSetting chat = new BooleanSetting("chat", "visuals.anim.chat", true);
    public final BooleanSetting debugHud = new BooleanSetting("debug_hud", "visuals.anim.debug_hud", true);
    public final BooleanSetting perspective = new BooleanSetting("perspective", "visuals.anim.perspective", true);
    public final NumberSetting speed = Common.speed();

    public final Module module = new Module("animations", "Animations", "visuals.anim.desc", ModuleCategory.VISUAL,
        List.of(menuStyle, chat, debugHud, perspective, speed), on -> { if (!on) MenuAnimation.reset(); });

    private long chatScreenStart, chatScreenLast, messageStart, debugStart, debugLast, cameraStart;
    private Perspective lastPerspective;

    private static ModeSetting menuStyleSetting() {
        List<ModeSetting.Option> options = new ArrayList<>();
        for (MenuAnimation.Style s : MenuAnimation.Style.values()) options.add(new ModeSetting.Option(s.id(), "visuals.anim.menu." + s.id()));
        return new ModeSetting("menu_style", "visuals.anim.menu_style", options, MenuAnimation.Style.SMOOTH.id());
    }

    /** Client tick: pushes the menu style to the GUI and watches the camera perspective. */
    public void tick(MinecraftClient mc) {
        if (module.enabled()) {
            double s = speed.value();
            MenuAnimation.set(MenuAnimation.Style.byId(menuStyle.get()), s <= 0.001 ? 100f : (float) s);
        }
        Perspective p = mc.options.getPerspective();
        if (lastPerspective != null && p != lastPerspective && !p.isFirstPerson()) cameraStart = System.nanoTime();
        lastPerspective = p;
    }

    /** 0..1 progress of an animation that started at {@code start} and lasts {@code ms} at speed 1. */
    private float progress(long start, float ms) {
        double s = speed.value();
        if (s <= 0.001 || start == 0L) return 1f;
        float t = (float) ((System.nanoTime() - start) / 1e6 / (ms / s));
        return t >= 1f ? 1f : Math.max(0f, t);
    }

    // ---- chat ----

    /** Chat screen render: slides the input box up from the bottom edge. @return true when a matrix was pushed */
    public boolean beginChatScreen(DrawContext context) {
        long now = System.nanoTime();
        if (now - chatScreenLast > REOPEN_GAP_NANOS) chatScreenStart = now;
        chatScreenLast = now;
        if (!module.enabled() || !chat.value()) return false;
        float e = Easing.EXPO_OUT.apply(progress(chatScreenStart, 260f));
        if (e >= 1f) return false;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0f, (1f - e) * 16f);
        return true;
    }

    public void onChatMessage() { messageStart = System.nanoTime(); }

    /** Chat lines render: after a new message every line glides up by one line height. */
    public boolean beginChatHud(DrawContext context) {
        if (!module.enabled() || !chat.value()) return false;
        float e = Easing.CUBIC_OUT.apply(progress(messageStart, 200f));
        if (e >= 1f) return false;
        double scale = MinecraftClient.getInstance().options.getChatScale().getValue();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0f, (1f - e) * 9f * (float) scale);
        return true;
    }

    // ---- F3 ----

    public boolean beginDebugHud(DrawContext context) {
        long now = System.nanoTime();
        if (now - debugLast > REOPEN_GAP_NANOS) debugStart = now;
        debugLast = now;
        if (!module.enabled() || !debugHud.value()) return false;
        float e = Easing.EXPO_OUT.apply(progress(debugStart, 320f));
        if (e >= 1f) return false;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0f, -(1f - e) * 28f);
        return true;
    }

    // ---- F5 ----

    /** Third-person camera distance: grows from 0 to the vanilla distance after switching perspective. */
    public float cameraDistance(float vanilla) {
        if (!module.enabled() || !perspective.value()) return vanilla;
        return vanilla * Easing.CUBIC_OUT.apply(progress(cameraStart, 380f));
    }
}
