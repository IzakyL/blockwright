package dev.blockwright.agent.mixin;

import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;
import dev.blockwright.api.WorldDraw;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CuboidGizmo.class)
public abstract class CuboidGizmoMixin {
    @Inject(method = "emit", at = @At("HEAD"))
    private void blockwright$captureCuboid(GizmoPrimitives sink, float opacity, CallbackInfo callback) {
        if (!Hooks.WORLD_DRAW.active()) {
            return;
        }
        CuboidGizmo gizmo = (CuboidGizmo) (Object) this;
        var style = gizmo.style();
        if (style.hasStroke()) {
            DrawEvents.worldBox(WorldDraw.Kind.LINE_BOX, gizmo.aabb(), style.multipliedStroke(opacity));
        }
        if (style.hasFill()) {
            DrawEvents.worldBox(WorldDraw.Kind.FILLED_BOX, gizmo.aabb(), style.multipliedFill(opacity));
        }
    }
}
