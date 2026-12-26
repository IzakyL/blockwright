package blockwright.minecraft.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class ClientDisplay {
    private ClientDisplay() {
    }

    static Screen screen(Minecraft mc) {
        return mc.screen;
    }

    static Object overlay(Minecraft mc) {
        return mc.getOverlay();
    }

    static boolean hidden(Minecraft mc) {
        return mc.options.hideGui;
    }

    static void hidden(Minecraft mc, boolean hidden) {
        mc.options.hideGui = hidden;
    }
}
