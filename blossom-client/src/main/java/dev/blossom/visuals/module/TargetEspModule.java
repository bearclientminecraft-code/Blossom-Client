package dev.blossom.visuals.module;

import dev.blossom.aura.AuraEntrypoint;
import dev.blossom.aura.nursultan.NursGlue;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.client.gui.BlossomClientGui;
import net.minecraft.client.world.ClientWorld;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.combat.TargetPicker;
import dev.blossom.render.mc.esp.SoulTargetEsp;
import dev.blossom.render.mc.esp.nursultan.NursTargetEspController;
import dev.blossom.visuals.HookStatus;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Target Esp. Modes: the Nursultan aX renderers Circle ("ring"), Spirits ("ghosts"), Square ("rhombus")
 * (ports of pm/pY/pT driven by the az controller, 500 ms ON/OFF animation, hurt flash, rainbow hues) plus
 * the Blossom-style "soul" renderer ({@link SoulTargetEsp}, 3 orbiting plasma crescents).
 *
 * <p>Target, in this order: the entity the Aura currently aims at ({@link #setCombatTarget}, handed over each
 * tick by the Aura and the combat controllers), the entity you hit last within the hold window (Soul autoTarget),
 * otherwise the nearest living entity in range (visual pick, line of sight required).
 *
 * <p>Mode resolution: while the Aura module is enabled, its own "Target ESP" setting drives the effect
 * (the original aX setting); when Aura is off, this module's Mode row applies.
 */
public final class TargetEspModule {
    public static final String MODE_RING = "ring";
    public static final String MODE_GHOSTS = "ghosts";
    public static final String MODE_RHOMBUS = "rhombus";
    public static final String MODE_SOUL = "soul";
    public static final String MODE_NONE = "none";

    public static final float PICK_RANGE = 6.5f;

    public final ModeSetting mode = new ModeSetting("mode", "visuals.target_esp.mode", List.of(
        new ModeSetting.Option(MODE_RING, "visuals.target_esp.mode.ring"),
        new ModeSetting.Option(MODE_GHOSTS, "visuals.target_esp.mode.ghosts"),
        new ModeSetting.Option(MODE_RHOMBUS, "visuals.target_esp.mode.rhombus"),
        new ModeSetting.Option(MODE_SOUL, "visuals.target_esp.mode.soul"),
        new ModeSetting.Option(MODE_NONE, "visuals.target_esp.mode.none")), MODE_GHOSTS);
    public final BooleanSetting showFov = new BooleanSetting("show_fov", "visuals.target_esp.show_fov", true);
    public final BooleanSetting tintOnHit = new BooleanSetting("tint_on_hit", "visuals.target_esp.tint_on_hit", true);
    // Soul renderer controls (ids/keys existed before the Nursultan port; re-bound to SoulTargetEsp)
    public final NumberSetting speed = new NumberSetting("speed", "visuals.target_esp.speed", 4.2, 1.0, 10.0, 0.1);
    public final NumberSetting thickness = new NumberSetting("thickness", "visuals.target_esp.thickness", 0.34, 0.1, 0.8, 0.01);
    public final NumberSetting size = new NumberSetting("size", "visuals.target_esp.size", 0.62, 0.2, 1.5, 0.01);
    public final ModeSetting color = new ModeSetting("color", "visuals.target_esp.color", List.of(
        new ModeSetting.Option(COLOR_WHITE, "visuals.target_esp.color.white"),
        new ModeSetting.Option(COLOR_THEME, "visuals.target_esp.color.theme")), COLOR_WHITE);

    public static final String COLOR_WHITE = "white";
    public static final String COLOR_THEME = "theme";

    public final Module module = new Module("target_esp", "Target Esp", "visuals.target_esp.desc",
        ModuleCategory.VISUAL, List.<Setting<?>>of(mode, showFov, tintOnHit, speed, thickness, size, color), on -> {});

    private final NursTargetEspController controller = NursTargetEspController.INSTANCE;
    private final SoulTargetEsp soul = new SoulTargetEsp();
    private net.minecraft.client.world.ClientWorld world;
    private LivingEntity combatTarget;

    public TargetEspModule() {
        soul.registerAutoTarget();   // the "entity you hit last" fallback (manual attacks; Fabric event)
    }

    /** Client thread, once per tick: the entity the Aura aims at, or null. */
    public void setCombatTarget(LivingEntity target) { combatTarget = target; }

    public LivingEntity combatTarget() { return combatTarget; }

    /**
     * Effective render mode: the Aura's Target ESP setting while the Aura module is enabled (the original aX
     * row), otherwise this module's own Mode row.
     */
    public String effectiveMode() {
        dev.blossom.aura.AuraModule aura = AuraEntrypoint.aura();
        if (aura != null && aura.enabled()) return aura.targetEspMode();
        return mode.get();
    }

    public boolean currentModeNone() { return MODE_NONE.equals(effectiveMode()); }

    /**
     * The module draws its own FOV circle while it is active (module on, a render mode, Show FOV on).
     * When it does, the Aura's FOV circle is skipped so the two never double-draw (see AuraEntrypoint).
     */
    public boolean fovCircleWanted() {
        return module.enabled() && !currentModeNone() && showFov.value();
    }

    /** ARGB color of the module's FOV circle: White, or the current theme accent. */
    public int fovColor() {
        if (COLOR_THEME.equals(color.get())) {
            try {
                return 0xFF000000 | BlossomClientGui.context().accentThemes().current().palette().accent();
            } catch (RuntimeException e) {
                return 0xFFFFFFFF;
            }
        }
        return 0xFFFFFFFF;
    }

    /** World pass. */
    public void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !player.isAlive() || player.isSpectator() || client.options.hudHidden
            || !module.enabled()) {
            controller.reset();
            soul.reset();
            world = null;
            return;
        }
        if (world != client.world) {
            controller.reset();
            soul.reset();
            world = client.world;
            combatTarget = null;
        }
        String renderMode = effectiveMode();
        if (MODE_NONE.equals(renderMode)) return;
        HookStatus.hit("target_esp");

        if (MODE_SOUL.equals(renderMode)) {
            soul.speed = speed.get().floatValue();
            soul.radius = size.get().floatValue();
            soul.thickness = thickness.get().floatValue();
            soul.themeBase = COLOR_THEME.equals(color.get());
            soul.themeColor = this::themeAccent;   // tint color is the theme accent in both color modes
            soul.tintOnHit = tintOnHit.value();
            soul.render(resolveTarget(client, player), client.getRenderTickCounter().getTickProgress(false), camera);
            return;
        }

        LivingEntity entity = resolveTarget(client, player);
        NursTarget target = entity == null ? null : NursGlue.INSTANCE.snapshotTarget(entity);
        controller.renderWorld(renderMode, target, client.getRenderTickCounter().getTickProgress(false), camera,
            (c, t) -> t != null && NursGlue.INSTANCE.boxVisible(t.box().expand(0.5)));
    }

    /** HUD pass: the FOV circle (was: az.m_super(gV)) with the given ARGB color. */
    public void renderHud(dev.blossom.render.mc.Render2D r, int colorArgb) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        controller.renderFovCircle(null, r, colorArgb);
    }

    /**
     * Fallback chain when no controller handed a target over this tick: the entity hit last (within the Soul
     * hold window), otherwise the nearest living entity in range (visual pick, see TargetPicker).
     */
    private LivingEntity resolveTarget(MinecraftClient client, ClientPlayerEntity player) {
        if (combatTarget != null && combatTarget.isAlive() && !combatTarget.isRemoved() && combatTarget != player) {
            return combatTarget;
        }
        Entity hit = soul.autoTarget();
        if (hit instanceof LivingEntity l && l.isAlive() && !l.isRemoved() && l != player) return l;
        return TargetPicker.pickColumn(client, player, PICK_RANGE, PICK_RANGE);
    }

    private int themeAccent() {
        try {
            return BlossomClientGui.context().accentThemes().current().palette().accent();
        } catch (RuntimeException e) {
            return 0xFFFF3B5C;
        }
    }
}
