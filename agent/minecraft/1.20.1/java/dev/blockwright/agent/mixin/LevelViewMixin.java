package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelViewMixin {
    // In 1.20.1 the world pose stack includes the camera rotation.
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void blockwright$captureView(
        PoseStack poses, float partialTick, long time, boolean outline, Camera camera,
        GameRenderer renderer, LightTexture light, Matrix4f projection, CallbackInfo callback
    ) {
        if (Hooks.WORLD_DRAW.active()) {
            DrawEvents.setWorldView(poses.last().pose());
        }
    }
}
