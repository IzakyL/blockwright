package dev.blockwright.agent;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Delivers epoch markers on the same ordered connection as world updates. */
final class EpochTransport {
    private EpochTransport() {
    }

    record Payload(String serverId, long epoch, long nonce) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BlockwrightMod.MOD_ID, "epoch"));
        static final StreamCodec<ByteBuf, Payload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Payload::serverId,
            ByteBufCodecs.VAR_LONG, Payload::epoch,
            ByteBufCodecs.VAR_LONG, Payload::nonce,
            Payload::new);

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
        PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
            EpochChannel.queue(context.player(), payload.nonce()));
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) ->
            send(listener.player, EpochChannel.current(), 0L));
        // The client may advertise its channel after the join callback.
        S2CPlayChannelEvents.REGISTER.register((listener, sender, server, channels) -> {
            if (channels.contains(Payload.TYPE.id())) {
                EpochChannel.queue(listener.player, 0L);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(EpochChannel::flush);
    }

    static void send(ServerPlayer player, long epoch, long nonce) {
        if (ServerPlayNetworking.canSend(player, Payload.TYPE)) {
            ServerPlayNetworking.send(player, new Payload(EpochChannel.SERVER_ID, epoch, nonce));
        }
    }

    static void request(long nonce) {
        ClientPlayNetworking.send(new Payload("", 0L, nonce));
    }

    static final class ClientChannel {
        private ClientChannel() {
        }

        static void register() {
            ClientPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
                EpochChannel.received(payload.serverId(), payload.epoch(), payload.nonce()));
            ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> EpochChannel.disconnected());
        }

        static boolean open() {
            return net.minecraft.client.Minecraft.getInstance().getConnection() != null
                && ClientPlayNetworking.canSend(Payload.TYPE);
        }
    }
}
