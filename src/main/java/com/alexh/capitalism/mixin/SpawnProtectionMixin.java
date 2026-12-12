package com.alexh.capitalism.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Vanilla spawn protection (server.properties spawn-protection) stays on: nobody but ops breaks or builds near the
// world spawn. But right-clicking a block there works for everyone: doors, trapdoors, buttons, chests, the job tables,
// the Wishing Well... (town/TownProtection.onSpawnUse keeps the item in hand from doing anything there, and keeps
// decorations like flower pots and signs as they are). And the red "... is under spawn protection" line never shows
// (ServerPlayerSpawnMessageMixin).
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SpawnProtectionMixin {

    // the first check: under spawn protection, vanilla stops here (with the message); go on to the block instead
    @Redirect(method = "handleUseItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;isUnderSpawnProtection(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean capitalism$useAtSpawn(MinecraftServer server, ServerLevel level, BlockPos pos, Player player) {
        return false;
    }

    // the second: mayInteract is false under spawn protection too (and outside the world border: that stays)
    @Redirect(method = "handleUseItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;mayInteract(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean capitalism$mayUseAtSpawn(ServerLevel level, Entity entity, BlockPos pos) {
        return level.mayInteract(entity, pos) || (entity instanceof ServerPlayer && level.getWorldBorder().isWithinBounds(pos));
    }
}
