package dev.blockwright.agent.mixin;

import dev.blockwright.api.LegacyTicks;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
abstract class ServerLevelTickMixin {
    @Inject(method = {"tick", "m_8793_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void blockwright$freezeSimulation(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (LegacyTicks.of(level.getServer()).runsNormally()) {
            return;
        }

        // Keep chunk loading, player input and replication alive. Passing false skips the entire
        // tickChunks pass, including broadcasts, so send changes explicitly before the epoch barrier.
        ServerChunkCache chunks = level.getChunkSource();
        chunks.tick(hasTimeLeft, false);
        Set<Entity> vehicles = new HashSet<>();
        for (ServerPlayer player : List.copyOf(level.players())) {
            Entity root = player.getRootVehicle();
            if (!root.isRemoved() && (root == player || vehicles.add(root))) {
                level.tickNonPassenger(root);
            }
        }
        for (ChunkHolder holder : chunks.chunkMap.getChunks()) {
            LevelChunk chunk = holder.getTickingChunk();
            if (chunk != null) {
                holder.broadcastChanges(chunk);
            }
        }
        chunks.chunkMap.tick();
        level.entityManager.tick();
        ci.cancel();
    }
}
