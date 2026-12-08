package dev.blossom.visuals.mixin;

import dev.blossom.visuals.HookStatus;
import dev.blossom.visuals.Visuals;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ambience > Time Set: every client-side read of the time of day (sky, sun, light, timelines) gets the chosen time. */
@Mixin(ClientWorld.Properties.class)
public abstract class ClientWorldPropertiesMixin {
    @Inject(method = "getTimeOfDay", at = @At("RETURN"), cancellable = true)
    private void blossom$timeOfDay(CallbackInfoReturnable<Long> cir) {
        long vanilla = cir.getReturnValue();
        long t = Visuals.ambience().timeOfDay(vanilla);
        if (t != vanilla) {
            HookStatus.hit("time");
            cir.setReturnValue(t);
        }
    }
}
