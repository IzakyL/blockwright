package dev.blockwright.agent.mixin;

import net.minecraft.server.ServerTickRateManager;
import net.minecraft.world.TickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerTickRateManager.class)
public abstract class ServerTickRateManagerMixin extends TickRateManager {
    // The sprint check runs before TickRateManager.tick(). After a frozen tick the previous
    // runGameElements is false, so vanilla otherwise advances once without charging the sprint.
    @Inject(method = "checkShouldSprintThisTick", at = @At("HEAD"))
    private void blockwright$countFirstSprintTick(CallbackInfoReturnable<Boolean> callback) {
        if (!isFrozen()) {
            runGameElements = true;
        }
    }
}
