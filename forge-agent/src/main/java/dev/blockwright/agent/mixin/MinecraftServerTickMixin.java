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
    // Both the development and installed Forge names; the agent does not depend on a runtime refmap.
    @Inject(method = {"tickServer", "m_5705_"}, at = @At("HEAD"), remap = false)
    private void blockwright$beginTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        server.nextTickTime = LegacyTicks.of(server).beginTick(server.nextTickTime, Util.getMillis());
    }

    @Inject(method = {"tickServer", "m_5705_"}, at = @At("RETURN"), remap = false)
    private void blockwright$finishTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        server.nextTickTime = LegacyTicks.of(server).finishTick(server.nextTickTime);
    }
}
