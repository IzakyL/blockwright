package blockwright.minecraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.blockwright.api.MemberNames;
import java.lang.reflect.Field;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

final class ClientFields {
    private static final Field LEFT = field("leftPos");
    private static final Field TOP = field("topPos");

    private ClientFields() {
    }

    static InputConstants.Key boundKey(KeyMapping mapping) {
        return InputConstants.getKey(mapping.saveString());
    }

    static int left(AbstractContainerScreen<?> screen) {
        return position(LEFT, screen);
    }

    static int top(AbstractContainerScreen<?> screen) {
        return position(TOP, screen);
    }

    private static Field field(String name) {
        Class<?> owner = AbstractContainerScreen.class;
        try {
            Field field = owner.getDeclaredField(MemberNames.field(owner, name));
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException failure) {
            throw new IllegalStateException("Missing container field " + name, failure);
        }
    }

    private static int position(Field field, AbstractContainerScreen<?> screen) {
        try {
            return field.getInt(screen);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot read " + field, failure);
        }
    }
}
