package dev.blockwright.agent.mixin;

import dev.blockwright.api.FogOverride;
import dev.blockwright.api.FogRange;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    // 1.21.11 writes the fog parameters directly to the GPU buffer before setupFog returns.
    @ModifyArgs(method = "setupFog", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void blockwright$overrideDistance(Args arguments) {
        FogOverride override = Hooks.TERRAIN_FOG.get();
        if (override == null) {
            return;
        }
        FogRange range;
        try {
            range = override.fog(arguments.get(6));
        } catch (Throwable failure) {
            return;
        }
        if (range != null) {
            arguments.set(5, range.start());
            arguments.set(6, range.end());
        }
    }
}
