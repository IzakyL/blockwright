package dev.blockwright.agent.mixin;

import com.mojang.renderpearl.backend.api.GpuSurfaceBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.blockwright.agent.ClientOffscreen;
import java.util.function.BooleanSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanDevice.class)
public class VulkanDeviceMixin {
    @Inject(method = "createSurface", at = @At("HEAD"), cancellable = true)
    private void blockwright$presentNothing(long window, BooleanSupplier vsync, boolean dxgi,
            CallbackInfoReturnable<GpuSurfaceBackend> info) {
        if (ClientOffscreen.enabled()) {
            info.setReturnValue(new ClientOffscreen.NoSurface());
        }
    }
}
