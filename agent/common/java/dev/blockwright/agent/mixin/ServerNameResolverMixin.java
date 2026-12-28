package dev.blockwright.agent.mixin;

import dev.blockwright.agent.ClientAddressCheck;

import net.minecraft.client.multiplayer.resolver.AddressCheck;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerNameResolver.class)
public class ServerNameResolverMixin {
    @Redirect(
        method = "<clinit>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/resolver/AddressCheck;createFromService()Lnet/minecraft/client/multiplayer/resolver/AddressCheck;"
        )
    )
    private static AddressCheck blockwright$joinLocalServersWithoutBlockList() {
        return new ClientAddressCheck(AddressCheck::createFromService);
    }
}
