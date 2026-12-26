package dev.blockwright.agent.mixin;

import dev.blockwright.agent.DrawEvents;
import dev.blockwright.api.Hooks;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    @Inject(
        method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
        at = @At("HEAD")
    )
    private void blockwright$captureItem(
        LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, CallbackInfo callback
    ) {
        if (!Hooks.GUI_DRAW.active()) {
            return;
        }
        DrawEvents.guiItem((GuiGraphicsExtractor) (Object) this, stack, x, y);
    }

    @Inject(
        method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;IIIII)V",
        at = @At("HEAD")
    )
    private void blockwright$captureFill(
        RenderPipeline pipeline, int x1, int y1, int x2, int y2, int color, CallbackInfo callback
    ) {
        if (!Hooks.GUI_DRAW.active()) {
            return;
        }
        DrawEvents.guiRect((GuiGraphicsExtractor) (Object) this, x1, y1, x2, y2, color, null);
    }

    @Inject(
        method = "fillGradient(IIIIII)V",
        at = @At("HEAD")
    )
    private void blockwright$captureFillGradient(
        int x1, int y1, int x2, int y2, int colorFrom, int colorTo,
        CallbackInfo callback
    ) {
        if (!Hooks.GUI_DRAW.active()) {
            return;
        }
        DrawEvents.guiRect(
            (GuiGraphicsExtractor) (Object) this, x1, y1, x2, y2, colorFrom, colorTo);
    }

    @Inject(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
        at = @At("HEAD"))
    private void blockwright$text(Font font, FormattedCharSequence text, int x, int y, int color,
                                  boolean shadow, CallbackInfo callback) {
        if (DrawEvents.textWanted()) {
            DrawEvents.fontSequence(font, text, x, y, color, DrawEvents.guiMatrix((GuiGraphicsExtractor) (Object) this));
        }
    }
}
