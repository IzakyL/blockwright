package blockwright.minecraft.client;

import dev.blockwright.api.MemberNames;
import dev.blockwright.api.access.ChatComponentAccessor;
import dev.blockwright.api.access.GuiAccessor;

import java.util.List;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;

final class StateAccess {
    private StateAccess() {
    }

    static GuiAccessor hud(Minecraft mc) {
        return (GuiAccessor) mc.gui.hud;
    }

    static List<?> messages(Minecraft mc) {
        return ((ChatComponentAccessor) mc.gui.hud.getChat()).blockwright$allMessages();
    }

    static String text(Object message) {
        return ((GuiMessage) message).content().getString();
    }

    static float exhaustion(FoodData food) {
        try {
            var field = FoodData.class.getDeclaredField(MemberNames.field(FoodData.class, "exhaustionLevel"));
            field.setAccessible(true);
            return field.getFloat(food);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    static Camera camera(Minecraft mc) {
        return mc.gameRenderer.mainCamera();
    }

    static Vec3 position(Camera camera) {
        return camera.position();
    }

    static float yaw(Camera camera) {
        return camera.yRot();
    }

    static float pitch(Camera camera) {
        return camera.xRot();
    }
}
