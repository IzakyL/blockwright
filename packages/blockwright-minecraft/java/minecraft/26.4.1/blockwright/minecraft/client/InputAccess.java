package blockwright.minecraft.client;

import blockwright.minecraft.core.client.InputCodes;
import blockwright.minecraft.core.client.NativeInput;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLKeyboard;

import dev.blockwright.api.MemberNames;
import dev.blockwright.api.access.KeyboardHandlerAccessor;

import java.lang.reflect.Field;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class InputAccess {
    private static final Field LEFT = field(AbstractContainerScreen.class, "leftPos");
    private static final Field TOP = field(AbstractContainerScreen.class, "topPos");
    private static final Field TOOLTIP = field(AbstractWidget.class, "tooltip");

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(MemberNames.field(owner, name));
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    private static Object read(Field field, Object instance) {
        try {
            return field.get(instance);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException(error);
        }
    }

    private static MouseButtonEvent event(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
    }

    private InputAccess() {
    }

    static long window(Minecraft mc) {
        return mc.getWindow().handle();
    }

    static InputConstants.Key boundKey(KeyMapping mapping) {
        return InputConstants.getKey(mapping.saveString());
    }

    static int keysym(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYBOARD ? key.getValue() : InputConstants.UNKNOWN.getValue();
    }

    static int scancode(InputConstants.Key key) {
        return 0;
    }

    static void key(Minecraft mc, int code, int scan, int action, int modifiers) {
        int scancode = code == 0 ? scan : code;
        int mask = NativeInput.modifiers(modifiers);
        int symbol = SDLKeyboard.SDL_GetKeyFromScancode(scancode, (short) mask, true);
        boolean repeat = action == InputCodes.REPEAT;
        ((KeyboardHandlerAccessor) mc.keyboardHandler).blockwright$keyPress(window(mc),
            repeat ? InputConstants.REPEAT : action, new KeyEvent(scancode, symbol, mask, repeat));
    }

    static int left(AbstractContainerScreen<?> screen) {
        return (int) read(LEFT, screen);
    }

    static int top(AbstractContainerScreen<?> screen) {
        return (int) read(TOP, screen);
    }

    static boolean visible(AbstractWidget widget) {
        return widget.isVisible();
    }

    static Tooltip tooltip(AbstractWidget widget) {
        return ((WidgetTooltipHolder) read(TOOLTIP, widget)).get();
    }

    static boolean hasOverlay(Minecraft mc) {
        return mc.gui.overlay() != null;
    }

    static double x(Minecraft mc) {
        return mc.mouseHandler.getScaledXPos(mc.getWindow()) * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
    }

    static double y(Minecraft mc) {
        return mc.mouseHandler.getScaledYPos(mc.getWindow()) * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
    }

    static void drag(Screen screen, double x, double y, int button, double dx, double dy) {
        screen.mouseDragged(event(x, y, button), dx, dy);
    }

    static boolean click(Screen screen, double x, double y, int button) {
        return screen.mouseClicked(event(x, y, button), false);
    }

    static boolean release(Screen screen, double x, double y, int button) {
        return screen.mouseReleased(event(x, y, button));
    }

    static void press(AbstractButton widget, double x, double y, int button) {
        widget.onPress(event(x, y, button));
    }
}
