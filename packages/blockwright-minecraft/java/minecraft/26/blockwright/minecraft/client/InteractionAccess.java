package blockwright.minecraft.client;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

record InteractionAccess(InteractionResult at, InteractionResult fallback) {
    static String name(InteractionResult result) {
        if (result == InteractionResult.FAIL) return "fail";
        if (result == InteractionResult.PASS) return "pass";
        if (result == InteractionResult.CONSUME) return "consume";
        if (result == InteractionResult.SUCCESS_SERVER) return "success-server";
        if (result == InteractionResult.TRY_WITH_EMPTY_HAND) return "try-with-empty-hand";
        return "success";
    }

    static InteractionAccess interact(MultiPlayerGameMode mode, LocalPlayer player, Entity entity,
            EntityHitResult hit, InteractionHand hand) {
        return new InteractionAccess(mode.interact(player, entity, hit, hand), null);
    }
}
