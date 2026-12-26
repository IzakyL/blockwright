package dev.blockwright.agent;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Keeps epoch markers on the play connection, ordered with the updates they acknowledge. */
public final class EpochTransport {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(BlockwrightMod.MOD_ID, "epoch"), () -> VERSION,
        NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

    private EpochTransport() {
    }

    private record Payload(String serverId, long epoch, long nonce) {
        static Payload read(FriendlyByteBuf buffer) {
            return new Payload(buffer.readUtf(36), buffer.readVarLong(), buffer.readVarLong());
        }

        void write(FriendlyByteBuf buffer) {
            buffer.writeUtf(serverId, 36);
            buffer.writeVarLong(epoch);
            buffer.writeVarLong(nonce);
        }
    }

    static void register() {
        CHANNEL.messageBuilder(Payload.class, 0)
            .encoder(Payload::write)
            .decoder(Payload::read)
            .consumerMainThread((payload, context) -> {
                var source = context.get();
                if (source.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                    ServerPlayer player = source.getSender();
                    if (player != null) {
                        EpochChannel.queue(player, payload.nonce());
                    }
                } else {
                    EpochChannel.received(payload.serverId(), payload.epoch(), payload.nonce());
                }
            }).add();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            EpochChannel.flush(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player, EpochChannel.current(), 0L);
        }
    }

    static void send(ServerPlayer player, long epoch, long nonce) {
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Payload(EpochChannel.SERVER_ID, epoch, nonce));
        }
    }

    static void request(long nonce) {
        CHANNEL.sendToServer(new Payload("", 0L, nonce));
    }

    public static final class ClientChannel {
        private ClientChannel() {
        }

        static boolean open() {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            return connection != null && CHANNEL.isRemotePresent(connection.getConnection());
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            EpochChannel.disconnected();
        }
    }
}
