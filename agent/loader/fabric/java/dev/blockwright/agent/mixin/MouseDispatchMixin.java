package dev.blockwright.agent.mixin;

import dev.blockwright.api.MouseDispatch;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseDispatchMixin {
    // The synthetic mouseClicked and mouseReleased callbacks retain their intermediary names
    // in both 1.20.1 and 1.21.1. Read the actual result after screen event handlers have run.
    @Inject(method = {"method_1611", "method_1605"}, at = @At("RETURN"), remap = false, require = 2)
    private static void blockwright$screen(boolean[] handled, Screen screen, double x, double y, int button,
            CallbackInfo callback) {
        MouseDispatch.screenResult(handled[0]);
    }

    @Inject(method = "onPress", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/KeyMapping;set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V"))
    private void blockwright$keys(CallbackInfo callback) {
        MouseDispatch.updatedKeys();
    }

    @Inject(method = "onPress", at = @At("RETURN"))
    private void blockwright$returned(CallbackInfo callback) {
        MouseDispatch.returned();
    }
}
