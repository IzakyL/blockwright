package blockwright.minecraft.world;

import java.util.function.BiConsumer;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.server.ServerTickRateManager;

final class ServerAccess {
    private ServerAccess() {
    }

    static ServerTickRateManager ticks(MinecraftServer server) {
        return server.tickRateManager();
    }

    static long averageNanos(MinecraftServer server) {
        return server.getAverageTickTimeNanos();
    }

    static long[] tickTimes(MinecraftServer server) {
        return server.getTickTimesNanos();
    }

    static String chunkStatus(LevelChunk chunk) {
        return String.valueOf(chunk.getPersistedStatus());
    }

    static CommandSourceStack capture(CommandSourceStack source, BiConsumer<Boolean, Integer> callback) {
        return source.withCallback(callback::accept);
    }
}
