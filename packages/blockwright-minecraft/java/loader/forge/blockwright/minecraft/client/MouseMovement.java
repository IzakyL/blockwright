package blockwright.minecraft.client;

import dev.blockwright.api.access.MouseHandlerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ForgeHooksClient;

final class MouseMovement {
    private MouseMovement() {
    }

    static boolean dispatch(Minecraft mc, double dx, double dy) {
        // Forge 1.20.1 dispatches in onMove, including two hooks around Screen.mouseDragged.
        var screen = mc.screen;
        var window = mc.getWindow();
        double scaleX = (double) window.getGuiScaledWidth() / window.getScreenWidth();
        double scaleY = (double) window.getGuiScaledHeight() / window.getScreenHeight();
        double x = InputAccess.x(mc) * scaleX;
        double y = InputAccess.y(mc) * scaleY;
        screen.mouseMoved(x, y);
        int button = ((MouseHandlerAccessor) mc.mouseHandler).blockwright$activeButton();
        if (button < 0) {
            return true;
        }
        double dragX = dx * scaleX;
        double dragY = dy * scaleY;
        if (!ForgeHooksClient.onScreenMouseDragPre(screen, x, y, button, dragX, dragY)
            && !screen.mouseDragged(x, y, button, dragX, dragY)) {
            ForgeHooksClient.onScreenMouseDragPost(screen, x, y, button, dragX, dragY);
        }
        return true;
    }
}
