package dev.blossom.visuals;

import dev.blossom.client.gui.GuiContext;
import dev.blossom.visuals.module.AmbienceModule;
import dev.blossom.visuals.module.AnimationsModule;
import dev.blossom.visuals.module.AtmosphereModule;
import dev.blossom.visuals.module.BlockOverlayModule;
import dev.blossom.visuals.module.CustomFogModule;
import dev.blossom.visuals.module.CustomHandModule;
import dev.blossom.visuals.hud.HudModule;
import dev.blossom.visuals.module.TargetEspModule;
import org.joml.Vector4f;

/** The Visuals modules (one instance each). Mixins reach them through the static accessors. Client thread only. */
public final class Visuals {
    private static final AmbienceModule AMBIENCE = new AmbienceModule();
    private static final AtmosphereModule ATMOSPHERE = new AtmosphereModule();
    private static final BlockOverlayModule BLOCK_OVERLAY = new BlockOverlayModule();
    private static final CustomFogModule FOG = new CustomFogModule();
    private static final AnimationsModule ANIMATIONS = new AnimationsModule();
    private static final CustomHandModule HAND = new CustomHandModule();
    private static final TargetEspModule TARGET_ESP = new TargetEspModule();
    private static final HudModule HUD = new HudModule();
    private static boolean registered;

    private Visuals() {}

    public static AmbienceModule ambience() { return AMBIENCE; }
    public static AtmosphereModule atmosphere() { return ATMOSPHERE; }
    public static BlockOverlayModule blockOverlay() { return BLOCK_OVERLAY; }
    public static CustomFogModule fog() { return FOG; }
    public static AnimationsModule animations() { return ANIMATIONS; }
    public static CustomHandModule hand() { return HAND; }
    public static TargetEspModule targetEsp() { return TARGET_ESP; }
    public static HudModule hud() { return HUD; }

    /** Adds the modules to the Visual tab; their saved state is applied by the GUI. Idempotent. */
    public static synchronized void register(GuiContext ctx) {
        if (registered) return;
        registered = true;
        ctx.registerModule(AMBIENCE.module);
        ctx.registerModule(ATMOSPHERE.module);
        ctx.registerModule(BLOCK_OVERLAY.module);
        ctx.registerModule(FOG.module);
        ctx.registerModule(ANIMATIONS.module);
        ctx.registerModule(HAND.module);
        ctx.registerModule(TARGET_ESP.module);
        ctx.registerModule(HUD.module);
    }

    /** Fog color: Custom Fog wins over Ambience (which blends the fog into its custom sky); Atmosphere tints the result last. */
    public static void fogColor(Vector4f color) {
        if (FOG.active()) FOG.tintColor(color);
        else AMBIENCE.tintFog(color);
        if (ATMOSPHERE.tintFog(color)) HookStatus.hit("fog");
    }
}
