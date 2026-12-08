package dev.blossom.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Hand: offsets/scales each first-person hand right after renderFirstPersonItem pushes its matrix, so the
 * vanilla equip, swing and item transforms happen on top. Parameters are taken by type (MixinExtras @Local), so
 * the hook survives the 1.21.9+ signature change (OrderedRenderCommandQueue instead of VertexConsumerProvider).
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", ordinal = 0, shift = At.Shift.AFTER))
    private void blossom$customHand(CallbackInfo ci, @Local(argsOnly = true) Hand hand, @Local(argsOnly = true) MatrixStack matrices) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Arm main = mc.player.getMainArm();
        Arm arm = hand == Hand.MAIN_HAND ? main : main.getOpposite();
        HookStatus.hit("hand");
        Visuals.hand().apply(matrices, arm);
    }
}
