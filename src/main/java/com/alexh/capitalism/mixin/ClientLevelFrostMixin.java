package com.alexh.capitalism.mixin;

import com.alexh.capitalism.client.WinterWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Winter (Calendar.md): the world is frosted. Every biome's grass, leaves and water colour fades towards a frosty
// white-blue while client/WinterWeather says it's winter in the overworld. Client only, and only colours: the blocks
// don't change. The colours are cached per chunk; WinterWeather redraws the world when the season turns.
@Mixin(ClientLevel.class)
public abstract class ClientLevelFrostMixin {

    @Inject(method = "calculateBlockTint", at = @At("RETURN"), cancellable = true)
    private void capitalism$frost(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
        if (!WinterWeather.winter()) return;
        int color = cir.getReturnValueI();
        if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) cir.setReturnValue(WinterWeather.frostGrass(color));
        else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) cir.setReturnValue(WinterWeather.frostLeaves(color));
        else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) cir.setReturnValue(WinterWeather.frostWater(color));
    }
}
