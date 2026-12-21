package dev.blockwright.agent.mixin;

import dev.blockwright.agent.ClientOffscreen;
import net.neoforged.neoforge.client.loading.NoVizFallback;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoVizFallback.class)
public class NoVizFallbackMixin {
    @Inject(method = "glVersion", at = @At("HEAD"), cancellable = true)
    private static void blockwright$contextVersion(CallbackInfoReturnable<String> info) {
        if (ClientOffscreen.enabled()) {
            // The GLFW_NO_API window has no GL version. Minecraft has already made our EGL
            // (or hidden WGL) render context current before FML checks mod feature bounds.
            int major = GL11.glGetInteger(GL30.GL_MAJOR_VERSION);
            int minor = GL11.glGetInteger(GL30.GL_MINOR_VERSION);
            if (major == 0) {
                throw new IllegalStateException("No current OpenGL context for FML feature checks");
            }
            info.setReturnValue(major + "." + minor);
        }
    }
}
