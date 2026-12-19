package blockwright.minecraft.core;

import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Version-specific reads for the shared JSON and NBT walkers. */
public final class DataAccess {
    private DataAccess() {
    }

    public static String id(ResourceKey<?> key) {
        return key.location().toString();
    }

    static int minY(Level level) {
        return level.getMinBuildHeight();
    }

    static int maxYExclusive(Level level) {
        return level.getMaxBuildHeight();
    }

    static Set<String> keys(CompoundTag tag) {
        return tag.getAllKeys();
    }

    static String text(Tag tag) {
        return tag.getAsString();
    }

    static long integer(NumericTag number) {
        return number.getAsLong();
    }

    static double decimal(NumericTag number) {
        return number.getAsDouble();
    }

    static CompoundTag save(Entity entity) {
        return entity.saveWithoutId(new CompoundTag());
    }

    static String itemName(ItemStack stack) {
        return stack.getItem().getDescription().getString();
    }

    static int selected(Player player) {
        return player.getInventory().selected;
    }

    static Iterable<ItemStack> equipment(LivingEntity living) {
        return living.getAllSlots();
    }
}
