package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RenderType.class)
abstract class RenderTypeMixin {
    @ModifyArg(
        method = "end",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/BufferBuilder$RenderedBuffer;)V"),
        index = 0
    )
    private BufferBuilder.RenderedBuffer blockwright$auditBatch(BufferBuilder.RenderedBuffer buffer) {
        if (Hooks.RENDER_BATCH.active()) {
            DrawEvents.batch(this, buffer.drawState().vertexCount());
        }
        return buffer;
    }
}
