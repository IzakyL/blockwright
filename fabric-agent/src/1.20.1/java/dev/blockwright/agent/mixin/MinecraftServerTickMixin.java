package dev.blockwright.agent.mixin;

import dev.blockwright.api.LegacyTicks;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerTickMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void blockwright$beginTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        server.nextTickTime = LegacyTicks.of(server).beginTick(server.nextTickTime, Util.getMillis());
    }

    // Fabric publishes END_SERVER_TICK at tickServer's tail. Restore the scheduling
    // deadline in its caller so every end-of-tick listener sees the work budget.
    @Inject(method = "runServer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V",
        shift = At.Shift.AFTER))
    private void blockwright$finishTick(CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        server.nextTickTime = LegacyTicks.of(server).finishTick(server.nextTickTime);
    }
}
