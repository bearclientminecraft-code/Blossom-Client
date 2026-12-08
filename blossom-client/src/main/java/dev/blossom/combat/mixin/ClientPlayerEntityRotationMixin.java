package dev.blossom.combat.mixin;

import dev.blossom.combat.math.AimMath.Rot;
import dev.blossom.combat.rotation.RotationManager;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silent rotation: while the vanilla movement packet is built, the player's yaw/pitch are the planned ones, afterwards the
 * real camera angles are restored. require = 0: if the target does not exist in a build the game still starts, the
 * controller sees {@link RotationManager#hookFired()} == false and refuses to attack silently (/blossomcombat hooks).
 * Target: yarn ClientPlayerEntity.sendMovementPackets() (mappings.dev lists it for 1.21.11).
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityRotationMixin {
    @Unique private float blossom$realYaw;
    @Unique private float blossom$realPitch;
    @Unique private boolean blossom$swapped;

    @Inject(method = "sendMovementPackets", at = @At("HEAD"), require = 0)
    private void blossom$swapIn(CallbackInfo ci) {
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        Rot plan = RotationManager.INSTANCE.takePlan(self);
        if (plan == null || !Float.isFinite(plan.yaw()) || !Float.isFinite(plan.pitch())) return;
        blossom$realYaw = self.getYaw();
        blossom$realPitch = self.getPitch();
        blossom$swapped = true;
        self.setYaw(plan.yaw());
        self.setPitch(plan.pitch());
    }

    @Inject(method = "sendMovementPackets", at = @At("RETURN"), require = 0)
    private void blossom$swapOut(CallbackInfo ci) {
        if (!blossom$swapped) return;
        blossom$swapped = false;
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        self.setYaw(blossom$realYaw);
        self.setPitch(blossom$realPitch);
    }
}
