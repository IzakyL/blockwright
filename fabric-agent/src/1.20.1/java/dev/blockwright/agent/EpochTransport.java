package dev.blockwright.agent;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Epoch markers travel on the play connection, behind the updates they acknowledge. */
final class EpochTransport {
    private static final ResourceLocation CHANNEL = new ResourceLocation(BlockwrightMod.MOD_ID, "epoch");

    private EpochTransport() {
    }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(CHANNEL, (server, player, handler, buffer, sender) -> {
            long nonce = buffer.readVarLong();
            server.execute(() -> EpochChannel.queue(player, nonce));
        });
        // The client advertises its channels after login. Publish the initial epoch only then.
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (channels.contains(CHANNEL)) {
                server.execute(() -> send(handler.player, EpochChannel.current(), 0L));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(EpochChannel::flush);
    }

    static void send(ServerPlayer player, long epoch, long nonce) {
        if (ServerPlayNetworking.canSend(player, CHANNEL)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            buffer.writeUtf(EpochChannel.SERVER_ID, 36);
            buffer.writeVarLong(epoch);
            buffer.writeVarLong(nonce);
            ServerPlayNetworking.send(player, CHANNEL, buffer);
        }
    }

    static void request(long nonce) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarLong(nonce);
        ClientPlayNetworking.send(CHANNEL, buffer);
    }

    static final class ClientChannel {
        private ClientChannel() {
        }

        static boolean open() {
            return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(CHANNEL);
        }

        static void register() {
            ClientPlayNetworking.registerGlobalReceiver(CHANNEL, (client, handler, buffer, sender) -> {
                String serverId = buffer.readUtf(36);
                long epoch = buffer.readVarLong();
                long nonce = buffer.readVarLong();
                client.execute(() -> EpochChannel.received(serverId, epoch, nonce));
            });
            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> EpochChannel.disconnected());
        }
    }
}
