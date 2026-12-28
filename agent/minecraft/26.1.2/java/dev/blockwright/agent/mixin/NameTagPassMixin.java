package dev.blockwright.agent.mixin;

import dev.blockwright.agent.DrawEvents;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Entity labels have their own draw kind. Do not also publish their foreground and shadow as world text.
@Mixin(NameTagFeatureRenderer.class)
public abstract class NameTagPassMixin {
    @Inject(method = "renderTranslucent", at = @At("HEAD"))
    private void blockwright$beginLabels(CallbackInfo callback) {
        DrawEvents.beginNameTag(null, null);
    }

    @Inject(method = "renderTranslucent", at = @At("RETURN"))
    private void blockwright$endLabels(CallbackInfo callback) {
        DrawEvents.endNameTag();
    }
}
