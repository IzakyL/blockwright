package dev.blockwright.agent.mixin;

import dev.blockwright.api.Hooks;

import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void blockwright$hurtShakeSlot(CallbackInfo callback) {
        if (Boolean.FALSE.equals(Hooks.HURT_SHAKE.get())) {
            callback.cancel();
        }
    }
}
