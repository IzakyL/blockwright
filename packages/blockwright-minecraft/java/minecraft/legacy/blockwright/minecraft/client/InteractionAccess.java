package blockwright.minecraft.client;

import blockwright.minecraft.core.client.ClientGame;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

record InteractionAccess(InteractionResult at, InteractionResult fallback) {
    static String name(InteractionResult result) {
        return ClientGame.lower(result);
    }

    static InteractionAccess interact(MultiPlayerGameMode mode, LocalPlayer player, Entity entity,
            EntityHitResult hit, InteractionHand hand) {
        InteractionResult at = mode.interactAt(player, entity, hit, hand);
        return new InteractionAccess(at, at.consumesAction() ? null : mode.interact(player, entity, hand));
    }
}
