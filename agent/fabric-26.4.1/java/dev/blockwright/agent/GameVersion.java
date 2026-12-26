package dev.blockwright.agent;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ClientboundPlayChannelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;

final class GameVersion {
    private GameVersion() {
    }

    static void registerPayload() {
        PayloadTypeRegistry.serverboundPlay().register(EpochTransport.Payload.TYPE, EpochTransport.Payload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EpochTransport.Payload.TYPE, EpochTransport.Payload.CODEC);
        ClientboundPlayChannelEvents.REGISTER.register((listener, sender, server, channels) -> {
            if (channels.contains(EpochTransport.Payload.TYPE.id())) {
                EpochChannel.queue(listener.player, 0L);
            }
        });
    }

    static ServerTickRateManager clock(MinecraftServer server) {
        return server.tickRateManager();
    }

    static boolean levelReady(Minecraft minecraft) {
        return minecraft.getConnection() != null && minecraft.getConnection().hasClientLoaded();
    }
}
