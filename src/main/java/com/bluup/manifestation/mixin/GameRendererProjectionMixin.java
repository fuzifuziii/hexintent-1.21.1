package com.bluup.manifestation.mixin;

import com.bluup.manifestation.client.menu.projection.MenuProjector;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererProjectionMixin {

    @Inject(
        method = "render(Lnet/minecraft/client/DeltaTracker;Z)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"
        )
    )
    private void manifestation$paintProjectedMenu(net.minecraft.client.DeltaTracker timer, boolean renderLevel, CallbackInfo ci) {
        MenuProjector.renderFrame(timer.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void manifestation$aimProjectedMenu(float partialTick, CallbackInfo ci) {
        MenuProjector.afterPick(partialTick);
    }
}
