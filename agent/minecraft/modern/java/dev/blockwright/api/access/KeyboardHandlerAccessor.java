package dev.blockwright.api.access;

import net.minecraft.client.KeyboardHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(KeyboardHandler.class)
public interface KeyboardHandlerAccessor extends dev.blockwright.api.KeyboardInput {
    @Invoker("keyPress")
    void blockwright$keyPress(long window, int action, net.minecraft.client.input.KeyEvent event);

    @Invoker("charTyped")
    void blockwright$charTypedEvent(long window, net.minecraft.client.input.CharacterEvent event);
}
