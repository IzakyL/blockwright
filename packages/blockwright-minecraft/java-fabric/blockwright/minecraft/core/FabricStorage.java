package blockwright.minecraft.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A snapshot of Fabric Transfer API views. The API is optional in a bare agent installation. */
record FabricStorage(List<ItemStack> stacks) {
    static FabricStorage find(Level level, BlockPos pos) {
        Class<?> storage;
        try {
            storage = Class.forName("net.fabricmc.fabric.api.transfer.v1.item.ItemStorage");
        } catch (ClassNotFoundException absent) {
            return null;
        }
        try {
            Class<?> lookup = Class.forName("net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup");
            Object sided = storage.getField("SIDED").get(null);
            Object items = lookup.getMethod("find", Level.class, BlockPos.class, Object.class)
                .invoke(sided, level, pos, null);
            if (items == null) {
                return null;
            }
            Class<?> view = Class.forName("net.fabricmc.fabric.api.transfer.v1.storage.StorageView");
            Class<?> variant = Class.forName("net.fabricmc.fabric.api.transfer.v1.item.ItemVariant");
            var resource = view.getMethod("getResource");
            var amount = view.getMethod("getAmount");
            var stack = variant.getMethod("toStack", int.class);
            List<ItemStack> stacks = new ArrayList<>();
            for (Object slot : (Iterable<?>) items) {
                long count = (long) amount.invoke(slot);
                stacks.add(count == 0 ? ItemStack.EMPTY : (ItemStack) stack.invoke(resource.invoke(slot),
                    (int) Math.min(Integer.MAX_VALUE, count)));
            }
            return new FabricStorage(stacks);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read Fabric item storage at " + pos, failure);
        }
    }

    int getSlots() {
        return stacks.size();
    }

    ItemStack getStackInSlot(int slot) {
        return stacks.get(slot);
    }
}
