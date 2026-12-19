package dev.blockwright.agent;

import dev.blockwright.api.LegacyTicks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.server.MinecraftServer;

final class GameVersion {
    private GameVersion() {
    }

    static LegacyTicks clock(MinecraftServer server) {
        return LegacyTicks.of(server);
    }

    static boolean levelReady(Minecraft minecraft) {
        return minecraft.getConnection() != null
            && !(minecraft.screen instanceof ReceivingLevelScreen);
    }
}
