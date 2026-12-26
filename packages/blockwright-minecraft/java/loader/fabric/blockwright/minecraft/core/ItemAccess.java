package blockwright.minecraft.core;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

final class ItemAccess {
    private ItemAccess() {
    }

    static CompoundTag save(Level level, BlockEntity blockEntity) {
        return blockEntity.saveWithoutMetadata(level.registryAccess());
    }

    static String components(ItemStack stack) {
        return stack.getComponentsPatch().isEmpty() ? null : stack.getComponentsPatch().toString();
    }

    static FabricStorage handler(Level level, BlockPos pos, BlockEntity blockEntity) {
        return FabricStorage.find(level, pos);
    }
}
