package dev.blockwright.agent.mixin;

import dev.blockwright.agent.ClientFrames;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftFrameMixin {
    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void blockwright$frame(boolean renderLevel, CallbackInfo ci) {
        ClientFrames.onRenderFrameEnd();
    }
}
