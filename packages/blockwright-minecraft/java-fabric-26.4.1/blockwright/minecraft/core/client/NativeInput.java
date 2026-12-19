package blockwright.minecraft.core.client;

import blockwright.minecraft.core.Fail;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLMouse;

/** Minecraft moved to SDL scancodes. Keep the SDK's GLFW numeric input contract. */
public final class NativeInput {
    private NativeInput() {
    }

    public static void cursor(long window, double x, double y) {
        SDLMouse.SDL_WarpMouseInWindow(window, (float) x, (float) y);
    }

    public static int button(int button) {
        return switch (button) {
            case InputCodes.MOUSE_BUTTON_LEFT -> InputConstants.MOUSE_BUTTON_LEFT;
            case InputCodes.MOUSE_BUTTON_RIGHT -> InputConstants.MOUSE_BUTTON_RIGHT;
            case InputCodes.MOUSE_BUTTON_MIDDLE -> InputConstants.MOUSE_BUTTON_MIDDLE;
            default -> button + 1;
        };
    }

    public static int wireButton(int button) {
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> InputCodes.MOUSE_BUTTON_LEFT;
            case InputConstants.MOUSE_BUTTON_RIGHT -> InputCodes.MOUSE_BUTTON_RIGHT;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> InputCodes.MOUSE_BUTTON_MIDDLE;
            default -> button - 1;
        };
    }

    public static int modifiers(int flags) {
        int mask = 0;
        if ((flags & InputCodes.MOD_SHIFT) != 0) mask |= InputConstants.MOD_SHIFT;
        if ((flags & InputCodes.MOD_CONTROL) != 0) mask |= InputConstants.MOD_CONTROL;
        if ((flags & InputCodes.MOD_ALT) != 0) mask |= InputConstants.MOD_ALT;
        if ((flags & InputCodes.MOD_SUPER) != 0) mask |= InputConstants.MOD_SUPER;
        if ((flags & 16) != 0) mask |= InputConstants.MOD_CAPS_LOCK;
        if ((flags & 32) != 0) mask |= InputConstants.MOD_NUM_LOCK;
        return mask;
    }

    public static int key(int code) {
        if (code >= 'A' && code <= 'Z') return InputConstants.KEY_A + code - 'A';
        if (code >= '1' && code <= '9') return InputConstants.KEY_1 + code - '1';
        if (code >= 290 && code <= 301) return InputConstants.KEY_F1 + code - 290;
        if (code >= 302 && code <= 313) return InputConstants.KEY_F13 + code - 302;
        if (code >= 321 && code <= 329) return InputConstants.KEY_NUMPAD1 + code - 321;
        return switch (code) {
            case -1, 0 -> 0;
            case '0' -> InputConstants.KEY_0;
            case ' ' -> InputConstants.KEY_SPACE;
            case 39 -> InputConstants.KEY_APOSTROPHE;
            case ',' -> InputConstants.KEY_COMMA;
            case '-' -> InputConstants.KEY_MINUS;
            case '.' -> InputConstants.KEY_PERIOD;
            case '/' -> InputConstants.KEY_SLASH;
            case ';' -> InputConstants.KEY_SEMICOLON;
            case '=' -> InputConstants.KEY_EQUALS;
            case '[' -> InputConstants.KEY_LBRACKET;
            case 92 -> InputConstants.KEY_BACKSLASH;
            case ']' -> InputConstants.KEY_RBRACKET;
            case 96 -> InputConstants.KEY_GRAVE;
            case 256 -> InputConstants.KEY_ESCAPE;
            case 257 -> InputConstants.KEY_RETURN;
            case 258 -> InputConstants.KEY_TAB;
            case 259 -> InputConstants.KEY_BACKSPACE;
            case 260 -> InputConstants.KEY_INSERT;
            case 261 -> InputConstants.KEY_DELETE;
            case 262 -> InputConstants.KEY_RIGHT;
            case 263 -> InputConstants.KEY_LEFT;
            case 264 -> InputConstants.KEY_DOWN;
            case 265 -> InputConstants.KEY_UP;
            case 266 -> InputConstants.KEY_PAGEUP;
            case 267 -> InputConstants.KEY_PAGEDOWN;
            case 268 -> InputConstants.KEY_HOME;
            case 269 -> InputConstants.KEY_END;
            case 280 -> InputConstants.KEY_CAPSLOCK;
            case 281 -> InputConstants.KEY_SCROLLLOCK;
            case 282 -> InputConstants.KEY_NUMLOCK;
            case 283 -> InputConstants.KEY_PRINTSCREEN;
            case 284 -> InputConstants.KEY_PAUSE;
            case 320 -> InputConstants.KEY_NUMPAD0;
            case 330 -> 99;  // SDL_SCANCODE_KP_PERIOD
            case 331 -> 84;  // SDL_SCANCODE_KP_DIVIDE
            case 332 -> InputConstants.KEY_MULTIPLY;
            case 333 -> 86;  // SDL_SCANCODE_KP_MINUS
            case 334 -> InputConstants.KEY_ADD;
            case 335 -> InputConstants.KEY_NUMPADENTER;
            case 336 -> InputConstants.KEY_NUMPADEQUALS;
            case InputCodes.KEY_LEFT_SHIFT -> InputConstants.KEY_LSHIFT;
            case InputCodes.KEY_LEFT_CONTROL -> InputConstants.KEY_LCONTROL;
            case InputCodes.KEY_LEFT_ALT -> InputConstants.KEY_LALT;
            case InputCodes.KEY_LEFT_SUPER -> InputConstants.KEY_LGUI;
            case InputCodes.KEY_RIGHT_SHIFT -> InputConstants.KEY_RSHIFT;
            case InputCodes.KEY_RIGHT_CONTROL -> InputConstants.KEY_RCONTROL;
            case InputCodes.KEY_RIGHT_ALT -> InputConstants.KEY_RALT;
            case InputCodes.KEY_RIGHT_SUPER -> InputConstants.KEY_RGUI;
            case 348 -> 118; // SDL_SCANCODE_MENU
            default -> throw Fail.invalid("no SDL scancode for GLFW key " + code);
        };
    }
}
