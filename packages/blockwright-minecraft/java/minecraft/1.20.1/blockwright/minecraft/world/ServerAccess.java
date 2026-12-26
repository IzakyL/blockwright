package blockwright.minecraft.world;

import java.util.function.BiConsumer;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.blockwright.api.LegacyTicks;

final class ServerAccess {
    private ServerAccess() {
    }

    static LegacyTicks ticks(MinecraftServer server) {
        return LegacyTicks.of(server);
    }

    static long averageNanos(MinecraftServer server) {
        return (long) (server.getAverageTickTime() * 1_000_000.0);
    }

    static long[] tickTimes(MinecraftServer server) {
        return server.tickTimes;
    }

    static String chunkStatus(LevelChunk chunk) {
        return String.valueOf(chunk.getStatus());
    }

    static CommandSourceStack capture(CommandSourceStack source, BiConsumer<Boolean, Integer> callback) {
        return source.withCallback((context, success, result) -> callback.accept(success, result));
    }
}
