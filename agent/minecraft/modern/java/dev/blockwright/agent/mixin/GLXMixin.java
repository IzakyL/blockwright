package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.platform.GLX;
import dev.blockwright.agent.ClientOffscreen;
import java.util.function.LongSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GLX.class)
public class GLXMixin {
    // This version picks X11 itself right before it starts GLFW, so the platform is chosen after that.
    @Inject(method = "_initGlfw", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwInit()Z"))
    private static void blockwright$selectDisplayPlatform(CallbackInfoReturnable<LongSupplier> info) {
        if (ClientOffscreen.enabled()) {
            ClientOffscreen.applyInitHints();
        }
    }
}
