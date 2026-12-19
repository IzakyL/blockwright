package dev.blockwright.agent.mixin;

import dev.blockwright.api.MouseDispatch;
import net.minecraft.client.MouseHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseDispatchMixin {
    @ModifyExpressionValue(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private boolean blockwright$clicked(boolean handled) {
        MouseDispatch.screenResult(handled);
        return handled;
    }

    @ModifyExpressionValue(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean blockwright$released(boolean handled) {
        MouseDispatch.screenResult(handled);
        return handled;
    }

    @Inject(method = "onButton", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/KeyMapping;set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V"))
    private void blockwright$keys(CallbackInfo callback) {
        MouseDispatch.updatedKeys();
    }

    @Inject(method = "onButton", at = @At("RETURN"))
    private void blockwright$returned(CallbackInfo callback) {
        MouseDispatch.returned();
    }
}
