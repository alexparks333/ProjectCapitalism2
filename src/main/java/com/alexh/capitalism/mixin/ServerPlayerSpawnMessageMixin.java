package com.alexh.capitalism.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// No red "x, y, z is under spawn protection" line on the screen (spawn protection itself still works): the block
// just stays as it is (its real state sent back, so a block the client started to break doesn't look broken).
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSpawnMessageMixin {

    @Inject(method = "sendSpawnProtectionMessage", at = @At("HEAD"), cancellable = true)
    private void capitalism$quiet(BlockPos pos, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        self.connection.send(new ClientboundBlockUpdatePacket(pos, self.level().getBlockState(pos)));
        ci.cancel();
    }
}
