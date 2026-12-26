package blockwright.minecraft.client;

import net.minecraft.client.Minecraft;

final class MouseMovement {
    private MouseMovement() {
    }

    static boolean dispatch(Minecraft mc, double dx, double dy) {
        // 1.20.1 dispatches drags immediately in onMove. Mouse will dispatch directly to the screen.
        return false;
    }
}
