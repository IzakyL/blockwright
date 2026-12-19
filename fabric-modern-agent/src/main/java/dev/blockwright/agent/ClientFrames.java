package dev.blockwright.agent;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.blockwright.api.Frame;
import dev.blockwright.api.Hooks;
import net.minecraft.client.Minecraft;

import java.util.concurrent.atomic.AtomicLong;

/** Counts rendered frames and publishes {@link Hooks#FRAME_RENDERED}. */
public final class ClientFrames {
    private static final AtomicLong OBSERVED_FRAMES = new AtomicLong(0L);

    private ClientFrames() {
    }

    public static void onRenderFrameEnd() {
        long index = OBSERVED_FRAMES.incrementAndGet();
        DrawEvents.endFrame();
        if (!Hooks.FRAME_RENDERED.active()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft.getMainRenderTarget();
        Hooks.FRAME_RENDERED.publish(new Frame(
            index, target.width, target.height,
            minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight(),
            target.getColorTexture() instanceof com.mojang.blaze3d.opengl.GlTexture texture ? texture.glId() : 0, 0, target, System.nanoTime()));
    }

    static long observedFrames() {
        return OBSERVED_FRAMES.get();
    }
}
