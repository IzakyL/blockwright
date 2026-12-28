package dev.blockwright.agent;

import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.api.GpuSurfaceBackend;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.lwjgl.sdl.SDLVideo;

/**
 * This version draws with Vulkan in an SDL window. The launcher selects SDL's offscreen video driver through the
 * environment, and the agent leaves out the presentation: captures read the game's own render target.
 */
public final class ClientOffscreen {
    private ClientOffscreen() {
    }

    public static boolean enabled() {
        return AgentTrace.isEnabled() && "offscreen".equals(SDLVideo.SDL_GetCurrentVideoDriver());
    }

    /** Whether the config asks for a software renderer. The launcher then offers the game no other device. */
    public static boolean software() {
        return AgentTrace.isEnabled()
            && "software".equalsIgnoreCase(System.getProperty("blockwright.display.device", "").trim());
    }

    public static void report() {
        if (AgentTrace.isEnabled()) {
            AgentTrace.emit("client.offscreen.context", AgentTrace.configuredRole("client"),
                Json.of("backend", "sdl", "platform", Objects.toString(SDLVideo.SDL_GetCurrentVideoDriver(), "")));
        }
    }

    /**
     * A surface that shows nothing. NVIDIA's driver cannot present to a headless Vulkan surface, so none is created.
     */
    public static final class NoSurface implements GpuSurfaceBackend {
        @Override
        public boolean isDXGI() {
            return false;
        }

        @Override
        public void configure(GpuSurface.Configuration configuration) {
        }

        @Override
        public boolean isSuboptimal() {
            return false;
        }

        @Override
        public void acquireNextTexture() {
        }

        @Override
        public void blitFromTexture(CommandEncoderBackend encoder, GpuTextureView texture) {
        }

        @Override
        public void present() {
        }

        @Override
        public Collection<GpuSurface.PresentMode> supportedPresentModes() {
            return List.of(GpuSurface.PresentMode.values());
        }

        @Override
        public void close() {
        }
    }
}
