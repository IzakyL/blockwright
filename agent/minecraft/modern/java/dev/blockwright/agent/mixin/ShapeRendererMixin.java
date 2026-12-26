package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShapeRenderer.class)
public abstract class ShapeRendererMixin {
    @Inject(method = "renderShape", at = @At("HEAD"))
    private static void blockwright$captureShape(PoseStack pose, VertexConsumer vertices, VoxelShape shape,
            double x, double y, double z, int color, float width, CallbackInfo callback) {
        if (Hooks.WORLD_DRAW.active() && DrawEvents.inWorldPass()) {
            DrawEvents.shape(pose, shape, x, y, z, (color >> 16 & 255) / 255f,
                (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        }
    }
}
