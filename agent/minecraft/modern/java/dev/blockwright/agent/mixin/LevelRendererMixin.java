package dev.blockwright.agent.mixin;

import dev.blockwright.agent.DrawEvents;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void blockwright$begin(CallbackInfo callback) {
        DrawEvents.beginWorldPass();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void blockwright$end(CallbackInfo callback) {
        DrawEvents.endWorldPass();
    }
}
