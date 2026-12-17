package blockwright.minecraft.client;

import dev.blockwright.api.access.MouseHandlerAccessor;
import net.minecraft.client.Minecraft;

final class MouseMovement {
    private MouseMovement() {
    }

    static boolean dispatch(Minecraft mc, double dx, double dy) {
        if (!mc.isWindowActive()) {
            return false;
        }
        MouseHandlerAccessor handler = (MouseHandlerAccessor) mc.mouseHandler;
        handler.blockwright$setAccumulatedDX(dx);
        handler.blockwright$setAccumulatedDY(dy);
        mc.mouseHandler.handleAccumulatedMovement();
        return true;
    }
}
