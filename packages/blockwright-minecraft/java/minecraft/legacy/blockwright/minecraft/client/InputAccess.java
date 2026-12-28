package blockwright.minecraft.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

final class InputAccess {
    private InputAccess() {
    }

    static long window(Minecraft mc) {
        return mc.getWindow().getWindow();
    }

    static InputConstants.Key boundKey(KeyMapping mapping) {
        return ClientFields.boundKey(mapping);
    }

    static int keysym(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYSYM ? key.getValue() : InputConstants.UNKNOWN.getValue();
    }

    static int scancode(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : 0;
    }

    static void key(Minecraft mc, int code, int scan, int action, int modifiers) {
        mc.keyboardHandler.keyPress(window(mc), code, scan, action, modifiers);
    }

    static int left(AbstractContainerScreen<?> screen) {
        return ClientFields.left(screen);
    }

    static int top(AbstractContainerScreen<?> screen) {
        return ClientFields.top(screen);
    }

    static boolean visible(AbstractWidget widget) {
        return widget.visible;
    }

    static Tooltip tooltip(AbstractWidget widget) {
        return widget.getTooltip();
    }

    static boolean hasOverlay(Minecraft mc) {
        return mc.getOverlay() != null;
    }

    static double x(Minecraft mc) {
        return mc.mouseHandler.xpos();
    }

    static double y(Minecraft mc) {
        return mc.mouseHandler.ypos();
    }

    static void drag(Screen screen, double x, double y, int button, double dx, double dy) {
        screen.mouseDragged(x, y, button, dx, dy);
    }

    static boolean click(Screen screen, double x, double y, int button) {
        return screen.mouseClicked(x, y, button);
    }

    static boolean release(Screen screen, double x, double y, int button) {
        return screen.mouseReleased(x, y, button);
    }

    static void press(AbstractButton widget, double x, double y, int button) {
        widget.onPress();
    }
}
