package blockwright.minecraft.core.client;

import dev.blockwright.api.Hooks;
import dev.blockwright.api.Registration;

import java.util.function.IntPredicate;

/**
 * Keys that read as held while an event is dispatched, on the {@link Hooks#KEY_DOWN} slot: screens ask GLFW
 * ({@code Screen.hasShiftDown}, {@code InputConstants.isKeyDown}) rather than read an event's modifier bits,
 * so a synthetic shift-click must also make shift read as down. The claim lasts exactly the dispatch.
 * Client thread.
 */
public final class HeldKeys {
    private HeldKeys() {
    }

    /** Whether native key {@code key} is one of the modifiers in the bit set {@code modifiers}. */
    public static boolean isModifierHeld(int modifiers, int key) {
        if (key == NativeInput.key(InputCodes.KEY_LEFT_SHIFT) || key == NativeInput.key(InputCodes.KEY_RIGHT_SHIFT)) {
            return (modifiers & InputCodes.MOD_SHIFT) != 0;
        }
        if (key == NativeInput.key(InputCodes.KEY_LEFT_CONTROL) || key == NativeInput.key(InputCodes.KEY_RIGHT_CONTROL)) {
            return (modifiers & InputCodes.MOD_CONTROL) != 0;
        }
        if (key == NativeInput.key(InputCodes.KEY_LEFT_ALT) || key == NativeInput.key(InputCodes.KEY_RIGHT_ALT)) {
            return (modifiers & InputCodes.MOD_ALT) != 0;
        }
        if (key == NativeInput.key(InputCodes.KEY_LEFT_SUPER) || key == NativeInput.key(InputCodes.KEY_RIGHT_SUPER)) {
            return (modifiers & InputCodes.MOD_SUPER) != 0;
        }
        return false;
    }

    /**
     * Runs {@code dispatch} with the modifier keys in {@code modifiers} (GLFW bits: shift 1, control 2, alt 4,
     * super 8) and the GLFW keys in {@code keys} reading as held; without any, it just runs.
     */
    public static void holding(int modifiers, int[] keys, Runnable dispatch) {
        if (modifiers == 0 && (keys == null || keys.length == 0)) {
            dispatch.run();
            return;
        }
        int[] extra = keys == null ? new int[0] : keys;
        IntPredicate held = key -> {
            if (isModifierHeld(modifiers, key)) {
                return true;
            }
            for (int each : extra) {
                if (NativeInput.key(each) == key) {
                    return true;
                }
            }
            return false;
        };
        try (Registration claim = Hooks.KEY_DOWN.claim(held)) {
            dispatch.run();
        }
    }

    public static void holding(int modifiers, Runnable dispatch) {
        holding(modifiers, null, dispatch);
    }
}
