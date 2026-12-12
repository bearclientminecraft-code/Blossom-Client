package dev.blossom.visuals;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which game hooks (mixins) of the Visuals modules have actually fired since start. All Visuals mixins use
 * require = 0, so a target that changed in 1.21.11 does not crash the game: it simply never fires and shows up here.
 * Check in game with {@code /blossomvisuals hooks}.
 */
public final class HookStatus {
    private static final Map<String, String> HOOKS = new LinkedHashMap<>();
    private static final Map<String, Boolean> HIT = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        HOOKS.put("time", "Ambience: Time Set (ClientWorld.Properties.getTimeOfDay)");
        HOOKS.put("sky", "Ambience: Custom Sky (WorldRenderEvents.END_MAIN)");
        HOOKS.put("fog", "Custom Fog / Ambience fog tint (FogRenderer.applyFog)");
        HOOKS.put("atmo_sky", "Atmosphere: Sky (SkyRendering.updateRenderState -> SkyRenderState.skyColor; 1.21.11)");
        HOOKS.put("atmo_clouds", "Atmosphere: Sky, clouds (CloudRenderer.renderClouds colour; 1.21.11)");
        HOOKS.put("atmo_overlay", "Atmosphere: Lighting and World overlay (InGameHud.render, head)");
        HOOKS.put("overlay", "Block Overlay: drawing (WorldRenderEvents.END_MAIN)");
        HOOKS.put("outline", "Block Overlay: hide vanilla outline (WorldRenderer.renderTargetBlockOutline)");
        HOOKS.put("target_esp", "Target Esp: Soul drawing (WorldPasses)");
        HOOKS.put("hand", "Custom Hand (HeldItemRenderer.renderFirstPersonItem)");
        HOOKS.put("hand_editor", "Custom Hand: editor in chat (ScreenEvents.afterRender)");
        HOOKS.put("camera", "Animations: F5 (Camera.clipToSpace)");
        HOOKS.put("debug", "Animations: F3 (DebugHud.render)");
        HOOKS.put("chat_screen", "Animations: chat input (ChatScreen.render)");
        HOOKS.put("chat_hud", "Animations: chat lines (ChatHud.render)");
        HOOKS.put("hud", "HUD: drawing (HudRenderCallback)");
        HOOKS.put("hud_editor", "HUD: editor in chat (ScreenEvents.afterRender)");
        HOOKS.put("hud_tps", "HUD: TPS (ClientPlayNetworkHandler.onWorldTimeUpdate)");
        HOOKS.put("chat_message", "Animations: new chat message (ChatHud.addVisibleMessage)");
    }

    private HookStatus() {}

    public static void hit(String id) {
        if (!HIT.containsKey(id)) HIT.put(id, Boolean.TRUE);
    }

    public static boolean fired(String id) { return HIT.containsKey(id); }

    /** id -> human readable description, in display order. */
    public static Map<String, String> all() { return HOOKS; }
}
