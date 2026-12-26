package blockwright.minecraft.core.client;

import org.lwjgl.glfw.GLFW;

/** Translates the SDK's GLFW wire codes at the game input boundary. */
public final class NativeInput {
    private NativeInput() {
    }

    public static void cursor(long window, double x, double y) {
        GLFW.glfwSetCursorPos(window, x, y);
    }

    public static int key(int code) {
        return code;
    }

    public static int button(int button) {
        return button;
    }

    public static int wireButton(int button) {
        return button;
    }

    public static int modifiers(int modifiers) {
        return modifiers;
    }
}
