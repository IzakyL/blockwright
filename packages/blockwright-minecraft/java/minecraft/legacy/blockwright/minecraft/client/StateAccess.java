package blockwright.minecraft.client;

import dev.blockwright.api.access.ChatComponentAccessor;
import dev.blockwright.api.access.GuiAccessor;

import java.util.List;

import net.minecraft.client.Camera;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;

final class StateAccess {
    private StateAccess() {
    }

    static GuiAccessor hud(Minecraft mc) {
        return (GuiAccessor) mc.gui;
    }

    static List<?> messages(Minecraft mc) {
        return ((ChatComponentAccessor) mc.gui.getChat()).blockwright$allMessages();
    }

    static String text(Object message) {
        return ((GuiMessage) message).content().getString();
    }

    static float exhaustion(FoodData food) {
        return food.getExhaustionLevel();
    }

    static Camera camera(Minecraft mc) {
        return mc.gameRenderer.getMainCamera();
    }

    static Vec3 position(Camera camera) {
        return camera.getPosition();
    }

    static float yaw(Camera camera) {
        return camera.getYRot();
    }

    static float pitch(Camera camera) {
        return camera.getXRot();
    }
}
