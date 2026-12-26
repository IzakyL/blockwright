package dev.blockwright.agent;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix4f;

final class GuiTransform {
    private GuiTransform() {
    }

    static Camera camera(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera();
    }

    static Matrix4f matrix(Object graphics) {
        var pose = ((GuiGraphicsExtractor) graphics).pose();
        return new Matrix4f()
            .m00(pose.m00()).m01(pose.m01())
            .m10(pose.m10()).m11(pose.m11())
            .m30(pose.m20()).m31(pose.m21());
    }
}
