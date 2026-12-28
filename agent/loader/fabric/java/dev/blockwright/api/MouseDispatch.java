package dev.blockwright.api;

import java.util.Map;

/** Observes a single mouse dispatch on the client thread, without retaining the prefab class loader. */
public final class MouseDispatch {
    private static final ThreadLocal<MouseDispatch> CURRENT = new ThreadLocal<>();
    private boolean screen;
    private boolean handled;
    private boolean keys;
    private boolean returned;

    private MouseDispatch() {
    }

    public static Map<String, Object> watch(Runnable dispatch) {
        MouseDispatch previous = CURRENT.get();
        MouseDispatch observation = new MouseDispatch();
        CURRENT.set(observation);
        try {
            dispatch.run();
            return Map.of(
                "preCanceled", !observation.returned && !observation.screen && !observation.keys,
                "postSent", observation.returned,
                "screenBranch", observation.screen,
                "screenHandled", observation.handled,
                "vanillaStateUpdated", observation.keys);
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void screenResult(boolean handled) {
        MouseDispatch current = CURRENT.get();
        if (current != null) {
            current.screen = true;
            current.handled = handled;
        }
    }

    public static void updatedKeys() {
        MouseDispatch current = CURRENT.get();
        if (current != null) {
            current.keys = true;
        }
    }

    public static void returned() {
        MouseDispatch current = CURRENT.get();
        if (current != null) {
            current.returned = true;
        }
    }
}
