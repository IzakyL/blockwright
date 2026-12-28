package dev.blockwright.agent.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.blockwright.agent.DrawEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Both direct and ordered submissions reach the collection with their original world pose.
@Mixin(SubmitNodeCollection.class)
public abstract class WorldTextMixin {
    @Inject(method = "submitText", at = @At("HEAD"))
    private void blockwright$captureText(PoseStack pose, float x, float y, FormattedCharSequence text,
            boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline,
            CallbackInfo callback) {
        if (DrawEvents.inWorldPass() && DrawEvents.textWanted()) {
            DrawEvents.fontSequence(Minecraft.getInstance().font, text, x, y, color, pose.last().pose());
        }
    }
}
