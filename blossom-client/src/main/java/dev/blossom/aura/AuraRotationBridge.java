package dev.blossom.aura;

import dev.blossom.aura.nursultan.NRot;
import dev.blossom.combat.math.AimMath.Rot;
import dev.blossom.combat.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Glue between the Nursultan rotation core and the game. The mode returns the rotation to send; this class hands it to
 * {@link RotationManager}, the single owner of silent rotation (the {@code sendMovementPackets} mixin puts it into this
 * tick's movement packet and restores the camera right after). {@link RotationManager} keeps one plan per tick, so only
 * one rotation consumer should run per tick (see {@link AuraModule}).
 */
public final class AuraRotationBridge {
    private AuraRotationBridge() {}

    /** The vanilla mouse sensitivity option, 0..1. */
    public static double sensitivity(MinecraftClient client) {
        return client.options.getMouseSensitivity().getValue();
    }

    /** The rotation the player's own mouse produced. */
    public static NRot real(ClientPlayerEntity player) {
        return new NRot(player.getYaw(), player.getPitch());
    }

    /** @return false when the rotation carries a non-finite angle and nothing was planned */
    public static boolean applySilent(ClientPlayerEntity player, NRot r) {
        if (!r.finite()) return false;
        RotationManager.INSTANCE.planSilent(player, new Rot(r.yaw(), r.pitch()));
        return true;
    }
}
