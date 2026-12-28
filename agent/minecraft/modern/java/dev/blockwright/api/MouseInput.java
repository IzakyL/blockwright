package dev.blockwright.api;

import net.minecraft.client.input.MouseButtonInfo;

public interface MouseInput {
    void blockwright$onButton(long window, MouseButtonInfo button, int action);
    MouseButtonInfo blockwright$buttonInfo();

    default void blockwright$onPress(long window, int button, int action, int modifiers) {
        blockwright$onButton(window, new MouseButtonInfo(button, modifiers), action);
    }

    default int blockwright$activeButton() {
        var button = blockwright$buttonInfo();
        return button == null ? -1 : button.button();
    }
}
