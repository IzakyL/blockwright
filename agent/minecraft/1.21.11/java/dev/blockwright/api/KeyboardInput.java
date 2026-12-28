package dev.blockwright.api;

public interface KeyboardInput {
    void blockwright$charTypedEvent(long window, net.minecraft.client.input.CharacterEvent event);

    default void blockwright$charTyped(long window, int codepoint, int modifiers) {
        blockwright$charTypedEvent(window, new net.minecraft.client.input.CharacterEvent(codepoint, modifiers));
    }
}
