package dev.blockwright.agent.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PreparedRenderType.class)
public abstract class RenderTypeMixin {
    @Inject(method = "drawFromBuffer", at = @At("HEAD"))
    private void blockwright$auditBatch(StagedVertexBuffer.ExecuteInfo draw, RenderPass pass, CallbackInfo callback) {
        blockwright$record(draw);
    }

    @Inject(method = "drawFromBufferOit", at = @At("HEAD"))
    private void blockwright$auditTranslucentBatch(
        StagedVertexBuffer.ExecuteInfo draw, OitStage stage, RenderPass pass, CallbackInfo callback
    ) {
        blockwright$record(draw);
    }

    @Unique
    private void blockwright$record(StagedVertexBuffer.ExecuteInfo draw) {
        if (!Hooks.RENDER_BATCH.active()) {
            return;
        }
        // Invert PrimitiveTopology.indexCount for the two quad-backed topologies.
        int vertices = switch (draw.topology()) {
            case LINES, QUADS -> draw.indexCount() / 6 * 4;
            default -> draw.indexCount();
        };
        DrawEvents.batch(this, vertices);
    }
}
