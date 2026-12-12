package dev.blossom.visuals.module;

import dev.blossom.client.gui.BlossomClientGui;
import dev.blossom.client.gui.module.Module;
import dev.blossom.client.gui.module.ModuleCategory;
import dev.blossom.client.gui.module.setting.ModeSetting;
import dev.blossom.client.gui.module.setting.Setting;
import dev.blossom.combat.TargetPicker;
import dev.blossom.render.mc.esp.NursultanTargetEsp;
import dev.blossom.visuals.HookStatus;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Target Esp: Nursultan's three world effects, Circle, Spirits and Square ({@link NursultanTargetEsp}), or None.
 *
 * <p>Two ways to get a target. Aura (and the other combat modules) hand over the entity each tick through
 * {@link #setCombatTarget}; Aura also passes its own "Show Target" style, which then wins over this module's Mode and
 * works while this module is off, as the original does. Without a combat target and with this module on, the nearest
 * living entity within {@link #PICK_RANGE} that the player can see is marked with Mode.
 *
 * <p>The show/hide factor is the original's animation object (jl, 500 ms). ASSUMED linear: its easing was not analysed.
 * The effect keeps drawing the last target while it fades out.
 */
public final class TargetEspModule {
    public static final String MODE_CIRCLE = "circle";
    public static final String MODE_SPIRITS = "spirits";
    public static final String MODE_SQUARE = "square";
    public static final String MODE_NONE = "none";

    /** Distance within which the nearest entity is picked when no combat module supplies a target. */
    public static final float PICK_RANGE = 6.5f;
    private static final double PICK_VERTICAL = 3.0;
    private static final long FADE_NANOS = 500_000_000L;

    public final ModeSetting mode = new ModeSetting("mode", "visuals.target_esp.mode", List.of(
        new ModeSetting.Option(MODE_CIRCLE, "visuals.target_esp.mode.circle"),
        new ModeSetting.Option(MODE_SPIRITS, "visuals.target_esp.mode.spirits"),
        new ModeSetting.Option(MODE_SQUARE, "visuals.target_esp.mode.square"),
        new ModeSetting.Option(MODE_NONE, "visuals.target_esp.mode.none")), MODE_SPIRITS);

    public final Module module = new Module("target_esp", "Target Esp", "visuals.target_esp.desc", ModuleCategory.VISUAL,
        List.<Setting<?>>of(mode), on -> {});

    private final NursultanTargetEsp esp = new NursultanTargetEsp();
    private ClientWorld world;
    private LivingEntity combatTarget;
    private String combatStyle;       // style requested by Aura for this tick, null when the target comes from elsewhere
    private LivingEntity shown;       // entity currently drawn (kept while fading out)
    private String shownStyle = MODE_NONE;
    private float anim;               // 0..1
    private long lastNanos;

    /** Client thread, once per tick: the entity the combat modules aim at, or null. Clears any style request. */
    public void setCombatTarget(LivingEntity target) {
        combatTarget = target;
        combatStyle = null;
    }

    /** Client thread, once per tick: Aura's target together with its Show Target style (circle, spirits, square). */
    public void setCombatTarget(LivingEntity target, String style) {
        combatTarget = target;
        combatStyle = style;
    }

    /** The entity the combat modules aim at (set each tick), or null. Read by the Target HUD. */
    public LivingEntity combatTarget() { return combatTarget; }

    /** World pass. */
    public void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !player.isAlive() || player.isSpectator() || client.options.hudHidden) {
            hardReset();
            return;
        }
        if (world != client.world) {
            hardReset();
            world = client.world;
            combatTarget = null;
            combatStyle = null;
        }
        long now = System.nanoTime();
        long dt = lastNanos == 0L ? 0L : Math.min(now - lastNanos, 100_000_000L);
        lastNanos = now;

        LivingEntity wanted = null;
        String style = MODE_NONE;
        if (combatStyle != null && usable(combatTarget, player)) {
            wanted = combatTarget;
            style = combatStyle;
        } else if (module.enabled()) {
            style = mode.get();
            wanted = usable(combatTarget, player) ? combatTarget : TargetPicker.pickColumn(client, player, PICK_RANGE, PICK_VERTICAL);
        }
        if (MODE_NONE.equals(style)) wanted = null;

        if (wanted != null) {
            if (wanted != shown || !style.equals(shownStyle)) {
                if (shown != wanted) esp.reset();
                shown = wanted;
                shownStyle = style;
            }
            anim = Math.min(1f, anim + (float) dt / FADE_NANOS);
        } else {
            anim = Math.max(0f, anim - (float) dt / FADE_NANOS);
            if (anim == 0f) { shown = null; return; }
        }
        if (shown == null || !shown.isAlive() && anim <= 0f) return;

        HookStatus.hit("target_esp");
        float partial = client.getRenderTickCounter().getTickProgress(false);
        int theme = BlossomClientGui.context().accentThemes().current().palette().accent();
        esp.render(matrices, consumers, camera, shown, partial, shownStyle, anim, theme);
    }

    private void hardReset() {
        esp.reset();
        shown = null;
        anim = 0f;
        lastNanos = 0L;
        world = null;
    }

    private static boolean usable(LivingEntity e, ClientPlayerEntity player) {
        return e != null && e != player && e.isAlive() && !e.isRemoved();
    }
}
