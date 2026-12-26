package blockwright.minecraft.media;

import net.minecraft.client.Minecraft;

final class TerrainReadiness {
    private TerrainReadiness() {
    }

    static String sample(Minecraft mc) {
        return mc.level != null && mc.levelRenderer.hasRenderedAllChunks()
            ? mc.level.getChunkSource().getLoadedChunksCount() + "/" + mc.levelRenderer.countRenderedChunks()
            : null;
    }
}
