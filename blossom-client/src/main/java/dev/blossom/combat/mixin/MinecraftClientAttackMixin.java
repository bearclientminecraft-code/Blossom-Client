package dev.blossom.combat.mixin;

import dev.blossom.combat.ClickHook;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the combat modules take over the player's own left click. Target: yarn MinecraftClient.doAttack() (boolean),
 * the same method {@link MinecraftAttackInvoker} already calls. require = 0: if it does not match in a build the game
 * still starts, {@link ClickHook#fired()} stays false and the modules never act (/blossomcombat hooks).
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientAttackMixin {
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void blossom$claimClick(CallbackInfoReturnable<Boolean> cir) {
        if (ClickHook.intercept((MinecraftClient) (Object) this)) cir.setReturnValue(false);
    }
}
