package blockwright.minecraft.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

final class ClientFields {
    private ClientFields() {
    }

    static InputConstants.Key boundKey(KeyMapping mapping) {
        return mapping.getKey();
    }

    static int left(AbstractContainerScreen<?> screen) {
        return screen.getGuiLeft();
    }

    static int top(AbstractContainerScreen<?> screen) {
        return screen.getGuiTop();
    }
}
