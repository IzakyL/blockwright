package dev.blockwright.agent.mixin;

import dev.blockwright.api.Hooks;
import dev.blockwright.api.WorldDraw;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    // Once extraction ends the render pass only keeps the model and interpolated position.
    @Inject(method = "finalizeRenderState", at = @At("RETURN"))
    private void blockwright$observeEntity(Entity entity, EntityRenderState state, CallbackInfo callback) {
        if (!Hooks.WORLD_DRAW.active()) {
            return;
        }
        if (state.nameTag != null) {
            Hooks.WORLD_DRAW.publish(new WorldDraw(WorldDraw.Kind.NAME_TAG, state.nameTag.getString(), null, entity,
                state.x, state.y, state.z, state.x, state.y, state.z, 0, 0, 0, 0, 0));
        }
        if (entity instanceof ItemEntity item && !state.isInvisible && !item.getItem().isEmpty()) {
            Hooks.WORLD_DRAW.publish(new WorldDraw(WorldDraw.Kind.ITEM, null, item.getItem(), null,
                state.x, state.y, state.z, state.x, state.y, state.z, 0, 0, 0, 0, 0));
        }
    }
}
