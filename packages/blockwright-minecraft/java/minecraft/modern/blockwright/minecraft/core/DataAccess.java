package blockwright.minecraft.core;

import java.util.Arrays;
import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueOutput;

/** Version-specific game calls for shared queries and player movement. */
public final class DataAccess {
    private DataAccess() {
    }

    public static String id(ResourceKey<?> key) {
        return key.identifier().toString();
    }

    public static void teleport(ServerPlayer player, ServerLevel level, double x, double y, double z, float yaw, float pitch) {
        player.teleportTo(level, x, y, z, Set.of(), yaw, pitch, false);
    }

    static int minY(Level level) {
        return level.getMinY();
    }

    static int maxYExclusive(Level level) {
        return level.getMaxY() + 1;
    }

    static Set<String> keys(CompoundTag tag) {
        return tag.keySet();
    }

    static String text(Tag tag) {
        return tag.asString().orElseGet(tag::toString);
    }

    static long integer(NumericTag number) {
        return number.longValue();
    }

    static double decimal(NumericTag number) {
        return number.doubleValue();
    }

    static CompoundTag save(Entity entity) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    static String itemName(ItemStack stack) {
        return stack.getItemName().getString();
    }

    static int selected(Player player) {
        return player.getInventory().getSelectedSlot();
    }

    static Iterable<ItemStack> equipment(LivingEntity living) {
        return Arrays.stream(EquipmentSlot.values()).map(living::getItemBySlot).toList();
    }
}
