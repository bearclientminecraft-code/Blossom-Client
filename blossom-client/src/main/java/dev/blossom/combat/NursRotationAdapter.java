package dev.blossom.combat;

import dev.blossom.aura.nursultan.NursGlue;
import dev.blossom.aura.nursultan.core.NursMath;
import dev.blossom.aura.nursultan.core.NursPlayer;
import dev.blossom.aura.nursultan.core.NursTarget;
import dev.blossom.aura.nursultan.core.RotValue;
import dev.blossom.aura.nursultan.rotation.AuraSettingsReader;
import dev.blossom.aura.nursultan.rotation.NursCtx;
import dev.blossom.aura.nursultan.rotation.RotationModes;
import dev.blossom.aura.nursultan.rotation.RotationProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;

/**
 * Bridge that lets Auto Mace / Auto Stun Slam use the seven Nursultan rotation modes
 * ({@link RotationModes}: grimVulcan, holyworld, matrixVulcan, legit, spooky, legitSnap, funtimeSnap)
 * through the exact same providers the Aura module uses. Nothing in {@code aura.nursultan} is modified:
 * this class only builds the per-tick {@link NursCtx} (same shape as {@code AuraModule.before}) and
 * post-processes the result (GCD quantization when the mode raises the flag, same as the Aura module).
 *
 * <p>Call contract, mirroring the Aura call site:
 * <ul>
 *   <li>one call per tick, only while the module is armed and has a candidate target;</li>
 *   <li>{@code attacking} carries the original call-site meaning "the module will attack this tick":
 *       attack cooldown full and the module's own readiness gates passed. The providers' algorithms are
 *       used unmodified — a mode that returns {@code null} on an attack tick (Spooky, was: {@code pg:
 *       if (bl) return null}) yields no rotation and therefore no attack that tick;</li>
 *   <li>the returned rotation is silent (goes out in the movement packet through the
 *       {@code RotationManager} plan, like GrimAC Snap); the camera never moves;</li>
 *   <li>the previous-rotation chaining ({@code cg} five-arg entry) is kept per module in
 *       {@link AttackConfig#lastNursRotation}.</li>
 * </ul>
 *
 * <p>The providers are singletons per mode shared with Aura; {@code CombatController.busy()} keeps the
 * one-rotation-per-tick contract so only one consumer runs per tick. The shared {@code NursGlue.ticksSinceAttack}
 * counter is incremented here (one tick of tracking) and reset by the controller after a real attack, exactly
 * like the Aura module does.
 */
final class NursRotationAdapter {
    private NursRotationAdapter() {}

    /**
     * Computes this tick's rotation for the given module with the selected mode.
     * @return the rotation to send silently, or null when the mode produced none this tick
     */
    static RotValue compute(AttackConfig cfg, RotationModes mode, MinecraftClient client,
                            ClientPlayerEntity player, LivingEntity target, float range, boolean attacking) {
        NursGlue glue = NursGlue.INSTANCE;
        NursPlayer p = glue.snapshotPlayer(client, player.isJumping());
        if (p == null) return null;
        NursTarget t = glue.snapshotTarget(target);
        if (t == null) return null;
        glue.ticksSinceAttack++;
        NursCtx ctx = new NursCtx(p, glue, new CombatRotationSettings(cfg.radius.get().floatValue()));
        RotationProvider provider = mode.provider(ctx);
        provider.onTick(ctx, t, range);
        RotValue result = provider.compute(ctx, t, attacking, range, cfg.lastNursRotation);
        if (result == null) return null;
        // was: AuraModule's cg.m_protected() handling — quantize onto the mouse grid when the mode raised the GCD flag
        if (result.gcd) {
            result = new RotValue(
                NursMath.gcdQuantize(player.getYaw(), result.yaw, p.sensitivity()),
                NursMath.gcdQuantize(player.getYaw(), result.pitch, p.sensitivity()),
                result.flagA, result.flagB, result.flagC, true);
        }
        return result;
    }

    /**
     * Fixed settings snapshot for the rotation modes when they run under Auto Mace / Auto Stun Slam.
     * Provenance: every value is the ported default of the corresponding Nursultan setting (the defaults
     * recorded in {@link dev.blossom.aura.nursultan.AuraSettings}); the only value taken from this module's
     * own settings is {@code attackRadius = Radius}. The combat modules deliberately do not expose the
     * Aura-only tuning sliders (yaw/pitch speed, random strength, rotate pitch, snap on hit, through walls);
     * changing any of these defaults is a settings task, not part of wiring the modes in.
     */
    private record CombatRotationSettings(float attackRadius) implements AuraSettingsReader {
        @Override public boolean enabled() { return true; }
        @Override public float detectionRadius() { return 1.0f; }          // AuraSettings default
        @Override public float yawSpeed() { return 0.9f; }                 // AuraSettings default (LEGIT only)
        @Override public float yawSpeedClamp() { return 20f; }             // AuraSettings default (LEGIT only)
        @Override public float randomStrength() { return 1.0f; }           // AuraSettings default (LEGIT only)
        @Override public boolean rotatePitch() { return false; }           // AuraSettings default
        @Override public float pitchSpeed() { return 0.05f; }              // AuraSettings default (LEGIT only)
        @Override public float pitchSpeedClamp() { return 2f; }            // AuraSettings default (LEGIT only)
        @Override public boolean normalizeInput() { return true; }         // AuraSettings default (GCD quantization)
        @Override public boolean snapOnHit() { return false; }             // AuraSettings default
        @Override public boolean attackThroughWalls() { return false; }    // AuraSettings default (line of sight kept)
    }
}
