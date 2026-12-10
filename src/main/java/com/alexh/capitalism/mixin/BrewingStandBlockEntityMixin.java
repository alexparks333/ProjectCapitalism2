package com.alexh.capitalism.mixin;

import com.alexh.capitalism.occupation.BartenderBrewing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Only a Bartender's Brewing Stand brews with Redstone or Glowstone (occupation/BartenderBrewing): for anyone else's
// it's simply not brewable (no fuel used, no bubbles, the ingredient stays).
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {

    @Inject(method = "isBrewable", at = @At("HEAD"), cancellable = true)
    private static void capitalism$bartenderUpgrades(ServerLevel level, BrewingStandBlockEntity stand, CallbackInfoReturnable<Boolean> cir) {
        if (!BartenderBrewing.allowed(stand)) cir.setReturnValue(false);
    }
}
