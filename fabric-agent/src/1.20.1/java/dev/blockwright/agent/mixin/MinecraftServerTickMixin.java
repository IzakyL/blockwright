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
}
