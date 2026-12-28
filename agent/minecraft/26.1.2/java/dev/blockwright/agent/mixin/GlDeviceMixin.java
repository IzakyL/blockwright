package dev.blockwright.agent.mixin;

import dev.blockwright.agent.ClientOffscreen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlDevice")
public class GlDeviceMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwMakeContextCurrent(J)V"))
    private void blockwright$makeContextCurrent(long window) {
        if (ClientOffscreen.enabled()) {
            ClientOffscreen.makeContextCurrent(window);
        } else {
            GLFW.glfwMakeContextCurrent(window);
        }
    }

    /** GLFW's Null platform answers a size limit with a resize, which the game cannot take this early. */
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
        target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowSizeLimits(JIIII)V"))
    private void blockwright$sizeLimits(long window, int minWidth, int minHeight, int maxWidth, int maxHeight) {
        if (!ClientOffscreen.usesEgl()) {
            GLFW.glfwSetWindowSizeLimits(window, minWidth, minHeight, maxWidth, maxHeight);
        }
    }

    @Redirect(method = "setVsync", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapInterval(I)V"))
    private void blockwright$swapInterval(int interval) {
        if (!ClientOffscreen.usesEgl()) {
            GLFW.glfwSwapInterval(interval);
        }
    }

    @Redirect(method = "presentFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V"))
    private void blockwright$swapBuffers(long window) {
        if (!ClientOffscreen.usesEgl()) {
            GLFW.glfwSwapBuffers(window);
        }
    }
}
