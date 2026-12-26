package blockwright.minecraft.world;

import java.util.Map;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

final class WorldAccess {
    private WorldAccess() {
    }

    static void stopSprinting(MinecraftServer server) {
        ServerAccess.ticks(server).stopSprinting();
    }

    static long dayTime(ServerLevel level) {
        return level.getDayTime();
    }

    static boolean isOp(MinecraftServer server, ServerPlayer player) {
        return server.getPlayerList().isOp(player.getGameProfile());
    }

    static void readRules(ServerLevel level, Map<String, Object> rules) {
        GameRules gameRules = level.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) {
                rules.put(key.getId(), gameRules.getRule(key).serialize());
            }
        });
    }
}
