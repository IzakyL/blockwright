package dev.blockwright.agent.mixin;

import dev.blockwright.agent.ClientLoadingFailure;
import net.minecraftforge.client.gui.LoadingErrorScreen;
import net.minecraftforge.fml.LoadingFailedException;
import net.minecraftforge.fml.ModLoadingWarning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.List;

@Mixin(value = LoadingErrorScreen.class, remap = false)
abstract class LoadingErrorScreenMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void blockwright$exitOnLoadingErrors(
        LoadingFailedException failure, List<ModLoadingWarning> warnings, File dumpedLocation, CallbackInfo callback
    ) {
        ClientLoadingFailure.exitOnModLoadingErrors(failure, dumpedLocation);
    }
}
