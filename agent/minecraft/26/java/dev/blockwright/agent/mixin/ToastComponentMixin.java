package dev.blockwright.agent.mixin;

import dev.blockwright.api.Hooks;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
public abstract class ToastComponentMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void blockwright$toastsSlot(GuiGraphicsExtractor graphics, CallbackInfo callback) {
        if (Boolean.FALSE.equals(Hooks.TOASTS.get())) {
            callback.cancel();
        }
    }
}
