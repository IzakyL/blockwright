package dev.blockwright.agent.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PreparedRenderType.class)
public abstract class RenderTypeMixin {
    @Inject(method = "drawFromBuffer", at = @At("HEAD"))
    private void blockwright$auditBatch(StagedVertexBuffer.ExecuteInfo draw, RenderPass pass, CallbackInfo callback) {
        if (Hooks.RENDER_BATCH.active()) {
            DrawEvents.batch(this, draw.indexCount());
        }
    }
}
