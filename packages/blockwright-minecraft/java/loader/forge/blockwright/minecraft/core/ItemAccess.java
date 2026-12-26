package blockwright.minecraft.core;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

final class ItemAccess {
    private ItemAccess() {
    }

    static CompoundTag save(Level level, BlockEntity blockEntity) {
        return blockEntity.saveWithoutMetadata();
    }

    static String components(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().toString() : null;
    }

    static IItemHandler handler(Level level, BlockPos pos, BlockEntity blockEntity) {
        return blockEntity == null ? null : blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
    }
}
