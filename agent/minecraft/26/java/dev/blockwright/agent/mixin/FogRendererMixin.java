package dev.blockwright.agent.mixin;

import dev.blockwright.api.FogOverride;
import dev.blockwright.api.FogRange;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void blockwright$overrideDistance(CallbackInfoReturnable<FogData> callback) {
        FogOverride override = Hooks.TERRAIN_FOG.get();
        if (override == null) {
            return;
        }
        FogData data = callback.getReturnValue();
        FogRange range;
        try {
            range = override.fog(data.renderDistanceEnd);
        } catch (Throwable failure) {
            return;
        }
        if (range != null) {
            data.renderDistanceStart = range.start();
            data.renderDistanceEnd = range.end();
        }
    }
}
