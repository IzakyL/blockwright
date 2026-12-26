package blockwright.minecraft.core;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

final class ItemAccess {
    private ItemAccess() {
    }

    static CompoundTag save(Level level, BlockEntity blockEntity) {
        return blockEntity.saveWithoutMetadata(level.registryAccess());
    }

    static String components(ItemStack stack) {
        return stack.getComponentsPatch().isEmpty() ? null : stack.getComponentsPatch().toString();
    }

    record Slots(ResourceHandler<ItemResource> handler) {
        int getSlots() {
            return handler.size();
        }

        ItemStack getStackInSlot(int slot) {
            return handler.getResource(slot).toStack(handler.getAmountAsInt(slot));
        }
    }

    static Slots handler(Level level, BlockPos pos, BlockEntity blockEntity) {
        var handler = Capabilities.Item.BLOCK.getCapability(level, pos, null, blockEntity, null);
        return handler == null ? null : new Slots(handler);
    }
}
