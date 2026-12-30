package dev.pixy.dualclash.client.mixin;

import dev.pixy.dualclash.client.ClientFight;
import dev.pixy.dualclash.client.EffectsDirector;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clean recording: replaces the HUD with letterbox bars and the impact flash. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void dualclash$hud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (!ClientFight.active()) return;
        int w = g.guiWidth(), h = g.guiHeight(), bar = h / 12;
        int alpha = (int) (EffectsDirector.flash * 180);
        if (alpha > 8) g.fill(0, 0, w, h, alpha << 24 | 0xFFFFFF);
        // Free mode leaves the HUD (and Flashback's controls) alone
        if (!ClientFight.cameraActive()) return;
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        ci.cancel();
    }
}
