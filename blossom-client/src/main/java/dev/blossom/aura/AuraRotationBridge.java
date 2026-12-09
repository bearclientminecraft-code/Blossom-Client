package dev.blossom.aura;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationResult;
import dev.blossom.combat.math.AimMath.Rot;
import dev.blossom.combat.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Glue between the pure {@code dev.blossom.aura.rotation} controller and the game. The controller returns the rotation to
 * send; this class hands it to {@link RotationManager}, the single owner of silent rotation (the
 * {@code sendMovementPackets} mixin puts it into this tick's movement packet and restores the camera right after).
 *
 * <p>Call order inside one client tick: START_CLIENT_TICK, after {@code CombatController.preTick} (it calls
 * {@code RotationManager.clear()} first; entry points run in fabric.mod.json order, so register the caller after
 * {@code CombatEntrypoint}). {@link RotationManager} keeps one plan per tick: a second {@code applySilent} in the same
 * tick replaces the first, so only one rotation consumer should run per tick.
 *
 * <p>{@code RotationResult.correctMovement()} (Rotation Correction) is NOT handled here: it needs a hook on the movement input
 * and there is none in the project yet. {@code applyVisually()} is already covered: {@code RotationManager.takePlan} feeds
 * the third-person model hook.
 */
public final class AuraRotationBridge {
    private AuraRotationBridge() {}

    /** The vanilla mouse sensitivity option, 0..1, as {@code RotationInput.sensitivity} expects. */
    public static double sensitivity(MinecraftClient client) {
        return client.options.getMouseSensitivity().getValue();
    }

    /** The rotation the player's own mouse produced (what {@code RotationInput.playerReal} wants). */
    public static Rotation real(ClientPlayerEntity player) {
        return new Rotation(player.getYaw(), player.getPitch());
    }

    /** @return false when the result carries a non-finite angle and nothing was planned */
    public static boolean applySilent(ClientPlayerEntity player, RotationResult result) {
        Rotation r = result.rotation();
        if (!Float.isFinite(r.yaw()) || !Float.isFinite(r.pitch())) return false;
        RotationManager.INSTANCE.planSilent(player, new Rot(r.yaw(), r.pitch()));
        return true;
    }
}
