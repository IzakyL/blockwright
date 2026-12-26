package dev.blockwright.api.access;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor extends dev.blockwright.api.MouseInput {
    @Invoker("onButton")
    void blockwright$onButton(long window, MouseButtonInfo button, int action);

    @Invoker("onScroll")
    void blockwright$onScroll(long window, double xOffset, double yOffset);

    @Accessor("xpos")
    void blockwright$setXpos(double xpos);

    @Accessor("ypos")
    void blockwright$setYpos(double ypos);

    @Accessor("accumulatedDX")
    void blockwright$setAccumulatedDX(double accumulatedDX);

    @Accessor("accumulatedDY")
    void blockwright$setAccumulatedDY(double accumulatedDY);

    @Accessor("activeButton")
    MouseButtonInfo blockwright$buttonInfo();

    @Accessor("mousePressedTime")
    double blockwright$mousePressedTime();
}
