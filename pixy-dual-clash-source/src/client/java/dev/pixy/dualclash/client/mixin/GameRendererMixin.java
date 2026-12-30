package dev.pixy.dualclash.client.mixin;

import dev.pixy.dualclash.client.ClientFight;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void dualclash$zoom(Camera camera, float partial, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        if (useSetting && ClientFight.cameraActive())
            cir.setReturnValue(ClientFight.camera(ClientFight.script(partial))[7] - dev.pixy.dualclash.client.EffectsDirector.flash * 9);
    }
}
