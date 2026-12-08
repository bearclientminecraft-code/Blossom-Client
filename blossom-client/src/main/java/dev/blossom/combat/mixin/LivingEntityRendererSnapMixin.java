package dev.blossom.combat.mixin;

import dev.blossom.combat.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shows the GrimAC Snap rotation on the player's own model in third person (F5), and only there: the camera is never
 * touched, and in first person nothing changes. After the vanilla render state of the local player is filled in, the body
 * and head yaw and the pitch are blended toward the last silent rotation by {@link RotationManager#visualWeight}.
 *
 * <p>UNVERIFIED against the 1.21.11 jar (written from memory): {@code LivingEntityRenderer.updateRenderState(LivingEntity,
 * LivingEntityRenderState, float)} and the yarn field names {@code bodyYaw}, {@code relativeHeadYaw}, {@code pitch} of
 * {@code LivingEntityRenderState}. The full descriptor is used because the generic method also has a bridge method.
 * require = 0: if it does not match the game still starts, the model simply does not show the snap
 * ({@code /blossomcombat hooks} reports whether this hook ran).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererSnapMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
        at = @At("RETURN"), require = 0)
    private void blossom$showSnap(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == null || entity != client.player) return;
        RotationManager rotations = RotationManager.INSTANCE;
        rotations.markRenderHook();
        if (client.options.getPerspective().isFirstPerson()) return;
        float w = rotations.visualWeight(System.nanoTime());
        if (w <= 0f) return;
        float yaw = rotations.visualYaw(), pitch = rotations.visualPitch();
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        state.bodyYaw = MathHelper.lerpAngleDegrees(w, state.bodyYaw, yaw);
        state.relativeHeadYaw = MathHelper.lerp(w, state.relativeHeadYaw, 0f);
        state.pitch = MathHelper.lerp(w, state.pitch, pitch);
    }
}
