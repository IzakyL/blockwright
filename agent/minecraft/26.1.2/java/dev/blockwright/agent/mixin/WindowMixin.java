package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.blockwright.agent.ClientOffscreen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Window.class)
public class WindowMixin {
    @Shadow private boolean focused;

    @Inject(method = "createGlfwWindow", at = @At(value = "INVOKE",
        target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
    private static void blockwright$windowHints(CallbackInfoReturnable<Long> info) {
        if (ClientOffscreen.usesEgl()) {
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
        } else {
            ClientOffscreen.applyWindowHints();
        }
    }

    @Inject(method = "onFocus", at = @At("HEAD"), cancellable = true)
    private void blockwright$managedFocus(long window, boolean active, CallbackInfo info) {
        if (ClientOffscreen.enabled()) {
            focused = true;
            info.cancel();
        }
    }

    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwDestroyWindow(J)V"))
    private void blockwright$releaseNativeContext(CallbackInfo info) {
        ClientOffscreen.releaseWindowContext(((Window) (Object) this).handle());
    }
}
