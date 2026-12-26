package blockwright.minecraft.world;

import java.util.Map;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;

final class WorldAccess {
    private WorldAccess() {
    }

    static void stopSprinting(MinecraftServer server) {
        ServerAccess.ticks(server).stopSprinting(server.createCommandSourceStack());
    }

    static long dayTime(ServerLevel level) {
        return level.getDefaultClockTime();
    }

    static boolean isOp(MinecraftServer server, ServerPlayer player) {
        return server.getPlayerList().isOp(player.nameAndId());
    }

    static void readRules(ServerLevel level, Map<String, Object> rules) {
        GameRules gameRules = level.getGameRules();
        gameRules.visitGameRuleTypes(new GameRuleTypeVisitor() {
            @Override
            public <T> void visit(GameRule<T> key) {
                rules.put(key.id(), gameRules.getAsString(key));
            }
        });
    }
}
