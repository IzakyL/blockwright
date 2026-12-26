package dev.blockwright.agent;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Delivers epoch markers on the same ordered connection as world updates. */
final class EpochTransport {
    private EpochTransport() {
    }

    record Payload(String serverId, long epoch, long nonce) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BlockwrightMod.MOD_ID, "epoch"));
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

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playBidirectional(Payload.TYPE, Payload.CODEC,
            EpochTransport::onPayload, EpochTransport::onPayload);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        EpochChannel.flush(event.getServer());
    }

    /** A joining client learns which server it is on, so an epoch from another server never stalls it. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player, EpochChannel.current(), 0L);
        }
    }

    static void send(ServerPlayer player, long epoch, long nonce) {
        if (player.connection.hasChannel(Payload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Payload(EpochChannel.SERVER_ID, epoch, nonce));
        }
    }

    private static void onPayload(Payload payload, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            if (context.player() instanceof ServerPlayer player) {
                EpochChannel.queue(player, payload.nonce());
            }
            return;
        }
        EpochChannel.received(payload.serverId(), payload.epoch(), payload.nonce());
    }

    static void request(long nonce) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new Payload("", 0L, nonce));
    }

    /** Kept apart so dedicated servers never load client classes. */
    static final class ClientChannel {
        private ClientChannel() {
        }

        static boolean open() {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            return connection != null && connection.hasChannel(Payload.TYPE);
        }

        @SubscribeEvent
        static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            EpochChannel.disconnected();
        }
    }
}
