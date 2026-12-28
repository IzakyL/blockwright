package blockwright.minecraft.media;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.debug.DebugFact;

final class CaptureAccess {
    private CaptureAccess() {
    }

    static RenderTarget target(Minecraft mc) {
        return mc.gameRenderer.mainRenderTarget();
    }

    static String debug(Minecraft mc) {
        DebugFact channels = new DebugFact();
        mc.getSoundManager().fillChannelDebug(channels);
        return channels.result().getString();
    }

    static void read(RenderTarget target, Consumer<NativeImage> callback) {
        Screenshot.takeScreenshot(target, callback);
    }

    static int[] pixels(NativeImage image) {
        return image.getPixelsABGR();
    }
}
