package dev.pixy.dualclash.client.mixin;

import dev.pixy.dualclash.client.ClientFight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fighters are drawn far from their real chunk section, which must not hide them. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "isSectionCompiledAndVisible", at = @At("HEAD"), cancellable = true, require = 0)
    private void dualclash$visible(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (ClientFight.active()) cir.setReturnValue(true);
    }
}
