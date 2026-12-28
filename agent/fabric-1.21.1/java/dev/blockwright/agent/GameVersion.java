package dev.blockwright.agent;

import dev.blockwright.api.access.ClientPacketListenerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.LevelLoadStatusManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;

final class GameVersion {
    private GameVersion() {
    }

    static ServerTickRateManager clock(MinecraftServer server) {
        return server.tickRateManager();
    }

    static boolean levelReady(Minecraft minecraft) {
        if (minecraft.getConnection() == null) return false;
        var connection = (ClientPacketListenerAccessor) minecraft.getConnection();
        LevelLoadStatusManager status = connection.blockwright$levelLoadStatusManager();
        return status == null || status.levelReady();
    }
}
