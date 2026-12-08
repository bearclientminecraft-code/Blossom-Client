package dev.blossom.visuals.module;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.combat.TargetPicker;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.render.SoulTargetRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Target Esp: marks a living entity with an effect picked by Mode. Soul is the orbiting soul effect
 * ({@link SoulTargetRenderer}), drawn in the accent color of the current theme.
 *
 * <p>Target: the entity Auto Mace / Auto Stun Slam currently aim at (handed over each tick by the combat controller via
 * {@link #setCombatTarget}), otherwise the nearest living entity within {@link SoulTargetRenderer#MAX_DISTANCE} that
 * the player can see. The module does not depend on the combat modules being on and never attacks or rotates anything.
 *
 * <p>Mode has two options because {@link ModeSetting} requires at least two; None draws nothing. Soul is the only
 * effect that exists.
 */
public final class TargetEspModule {
    public static final String MODE_SOUL = "soul";
    public static final String MODE_NONE = "none";

    public final ModeSetting mode = new ModeSetting("mode", "visuals.target_esp.mode", List.of(
        new ModeSetting.Option(MODE_SOUL, "visuals.target_esp.mode.soul"),
        new ModeSetting.Option(MODE_NONE, "visuals.target_esp.mode.none")), MODE_SOUL);

    public final Module module = new Module("target_esp", "Target Esp", "visuals.target_esp.desc", ModuleCategory.VISUAL,
        List.<Setting<?>>of(mode), on -> {});

    private final SoulTargetRenderer soul = new SoulTargetRenderer();
    private ClientWorld world;
    private LivingEntity combatTarget;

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
        float delta = client.getRenderTickCounter().getTickProgress(false);
        int accent = BlossomClientGui.context().accentThemes().current().palette().accent();
        soul.render(target, player, delta, camera, accent);
    }

    private LivingEntity target(MinecraftClient client, ClientPlayerEntity player) {
        LivingEntity hint = combatTarget;
        if (hint != null && hint.isAlive() && !hint.isRemoved() && hint != player) return hint;
        return TargetPicker.pick(client, player, SoulTargetRenderer.MAX_DISTANCE, false, 0);
    }
}
