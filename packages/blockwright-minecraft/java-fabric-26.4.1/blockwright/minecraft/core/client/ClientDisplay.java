package blockwright.minecraft.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class ClientDisplay {
    private ClientDisplay() {
    }

    static Screen screen(Minecraft mc) {
        return mc.gui.screen();
    }

    static Object overlay(Minecraft mc) {
        return mc.gui.overlay();
    }

    static boolean hidden(Minecraft mc) {
        return mc.gui.hud.isHidden();
    }

    static void hidden(Minecraft mc, boolean hidden) {
        if (hidden(mc) != hidden) {
            mc.gui.hud.toggle();
        }
    }
}
