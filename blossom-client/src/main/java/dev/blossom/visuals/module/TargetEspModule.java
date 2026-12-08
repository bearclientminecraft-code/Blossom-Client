package dev.blossom.visuals.module;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.BooleanSetting;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.NumberSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.combat.TargetPicker;
import dev.blossom.render.mc.esp.SoulTargetEsp;
import dev.blossom.visuals.HookStatus;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Target Esp: marks a living entity with an effect picked by Mode. Soul is the orbiting soul effect
 * ({@link SoulTargetEsp}). Settings: Speed, Thickness, Size, Color (White or the theme color) and Tint On Hit (the souls
 * flash in the theme color when the target is hit).
 *
 * <p>Target, in this order: the entity Auto Mace / Auto Stun Slam currently aim at (handed over each tick by the combat
 * controller via {@link #setCombatTarget}), the entity you hit last (held for {@code holdSeconds} by
 * {@link SoulTargetEsp#autoTarget}), otherwise the nearest living entity within {@link #PICK_RANGE} that the player can
 * see. The module does not depend on the combat modules being on and never attacks or rotates anything.
 *
 * <p>Mode has two options because {@link ModeSetting} requires at least two; None draws nothing. Soul is the only
 * effect that exists. With Color = Theme the souls already carry the theme color, so Tint On Hit has nothing left to show.
 */
public final class TargetEspModule {
    public static final String MODE_SOUL = "soul";
    public static final String MODE_NONE = "none";
    public static final String COLOR_THEME = "theme";
    public static final String COLOR_WHITE = "white";

    /** Distance within which the nearest entity is picked; also the Soul's draw range. */
    public static final float PICK_RANGE = 6.5f;

    private static final double BASE_RADIUS = 0.62;   // orbit radius of the effect at Size 1.00 (blocks)

    public final ModeSetting mode = new ModeSetting("mode", "visuals.target_esp.mode", List.of(
        new ModeSetting.Option(MODE_SOUL, "visuals.target_esp.mode.soul"),
        new ModeSetting.Option(MODE_NONE, "visuals.target_esp.mode.none")), MODE_SOUL);
    public final NumberSetting speed = new NumberSetting("speed", "visuals.target_esp.speed", 4.2, 0.5, 10.0, 0.1);
    public final NumberSetting thickness = new NumberSetting("thickness", "visuals.target_esp.thickness", 0.34, 0.10, 0.80, 0.01);
    public final NumberSetting size = new NumberSetting("size", "visuals.target_esp.size", 1.0, 0.5, 2.0, 0.05);
    public final ModeSetting color = new ModeSetting("color", "visuals.target_esp.color", List.of(
        new ModeSetting.Option(COLOR_WHITE, "visuals.target_esp.color.white"),
        new ModeSetting.Option(COLOR_THEME, "visuals.target_esp.color.theme")), COLOR_WHITE);
    public final BooleanSetting tintOnHit = new BooleanSetting("tint_on_hit", "visuals.target_esp.tint_on_hit", true);

    public final Module module = new Module("target_esp", "Target Esp", "visuals.target_esp.desc", ModuleCategory.VISUAL,
        List.<Setting<?>>of(mode, speed, thickness, size, color, tintOnHit), on -> {});

    private final SoulTargetEsp soul = new SoulTargetEsp();
    private ClientWorld world;
    private LivingEntity combatTarget;

    public TargetEspModule() {
        soul.range = PICK_RANGE;
        soul.themeColor = () -> BlossomClientGui.context().accentThemes().current().palette().accent();
        soul.registerAutoTarget();   // remembers the entity you hit last (Fabric AttackEntityCallback; also fires for the combat modules' hits)
    }

    /** Client thread, once per tick: the entity the combat modules aim at, or null. */
    public void setCombatTarget(LivingEntity target) { combatTarget = target; }

    /** The entity the combat modules aim at (set each tick), or null. Read by the Target HUD. */
    public LivingEntity combatTarget() { return combatTarget; }

    public boolean soulActive() { return module.enabled() && MODE_SOUL.equals(mode.get()); }

    /** World pass. Fades the effect out and resets its state whenever the module, the mode or the world state says so. */
    public void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !player.isAlive() || player.isSpectator() || client.options.hudHidden) {
            soul.reset();
            world = null;
            return;
        }
        if (world != client.world) {
            soul.reset();
            world = client.world;
            combatTarget = null;
        }
        LivingEntity target = soulActive() ? target(client, player) : null;
        if (!soulActive() && !module.enabled()) {
            soul.reset();
            return;
        }
        HookStatus.hit("target_esp");
        apply();
        float delta = client.getRenderTickCounter().getTickProgress(false);
        soul.render(target, delta, camera);
    }

    /** Copies the settings into the effect; cheap, done every frame so a change shows at once. */
    private void apply() {
        soul.speed = speed.get().floatValue();
        soul.thickness = thickness.get().floatValue();
        soul.radius = (float) (BASE_RADIUS * size.get());
        soul.themeBase = COLOR_THEME.equals(color.get());
        soul.tintOnHit = tintOnHit.get();
    }

    private LivingEntity target(MinecraftClient client, ClientPlayerEntity player) {
        LivingEntity hint = combatTarget;
        if (usable(hint, player)) return hint;
        Entity hit = soul.autoTarget();
        if (hit instanceof LivingEntity living && usable(living, player)) return living;
        return TargetPicker.pickColumn(client, player, PICK_RANGE, soul.verticalGone);
    }

    private static boolean usable(LivingEntity e, ClientPlayerEntity player) {
        return e != null && e != player && e.isAlive() && !e.isRemoved();
    }
}
