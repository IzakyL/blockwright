package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import dev.blockwright.api.WorldDraw;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class ShapeRendererMixin {
    @Inject(method = "submitHitOutline", at = @At("HEAD"))
    private void blockwright$captureShape(PoseStack pose, SubmitNodeCollector sink, RenderType type,
            BlockOutlineRenderState state, int color, float width, boolean highContrast, CallbackInfo callback) {
        if (Hooks.WORLD_DRAW.active()) {
            for (var box : state.shape().toAabbs()) {
                DrawEvents.worldBox(WorldDraw.Kind.LINE_BOX, box.move(state.pos()), color);
            }
        }
    }
}
