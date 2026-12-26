package dev.blockwright.agent.mixin;

import dev.blockwright.agent.DrawEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// All three overloads prepare glyphs directly. GUI text is captured separately on extraction.
@Mixin(Font.class)
public abstract class WorldTextMixin {
    @Inject(method = "drawInBatch(Ljava/lang/String;FFIZLorg/joml/Matrix4fc;"
        + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)V",
        at = @At("HEAD"))
    private void blockwright$captureString(String text, float x, float y, int color,
            boolean shadow, Matrix4fc matrix, MultiBufferSource buffers, Font.DisplayMode mode,
            int background, int light, CallbackInfo callback) {
        if (DrawEvents.inWorldPass() && DrawEvents.textWanted()) {
            DrawEvents.fontString((Font) (Object) this, text, x, y, color, new Matrix4f(matrix));
        }
    }

    @Inject(method = "drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4fc;"
        + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)V",
        at = @At("HEAD"))
    private void blockwright$captureComponent(Component text, float x, float y, int color,
            boolean shadow, Matrix4fc matrix, MultiBufferSource buffers, Font.DisplayMode mode,
            int background, int light, CallbackInfo callback) {
        if (DrawEvents.inWorldPass() && DrawEvents.textWanted()) {
            DrawEvents.fontSequence((Font) (Object) this, text.getVisualOrderText(), x, y, color, new Matrix4f(matrix));
        }
    }

    @Inject(method = "drawInBatch(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4fc;"
        + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)V",
        at = @At("HEAD"))
    private void blockwright$captureFormattedCharSequence(FormattedCharSequence text, float x, float y, int color,
            boolean shadow, Matrix4fc matrix, MultiBufferSource buffers, Font.DisplayMode mode,
            int background, int light, CallbackInfo callback) {
        if (DrawEvents.inWorldPass() && DrawEvents.textWanted()) {
            DrawEvents.fontSequence((Font) (Object) this, text, x, y, color, new Matrix4f(matrix));
        }
    }
}
