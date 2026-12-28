package dev.blockwright.agent.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import dev.blockwright.agent.ClientOffscreen;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanBackend.class)
public class VulkanBackendMixin {
    /** The game skips software devices. A config that asks for one gets it. */
    @Inject(method = "isDeviceCpu", at = @At("HEAD"), cancellable = true)
    private static void blockwright$acceptSoftware(VkPhysicalDevice device, CallbackInfoReturnable<Boolean> info) {
        if (ClientOffscreen.software()) {
            info.setReturnValue(false);
        }
    }
}
