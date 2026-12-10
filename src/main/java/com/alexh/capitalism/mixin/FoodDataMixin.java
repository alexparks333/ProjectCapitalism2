package com.alexh.capitalism.mixin;

import com.alexh.capitalism.librarian.Skill;
import com.alexh.capitalism.librarian.Skills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// First Aid Basics (a skill book lesson, librarian/Skill): natural healing (from a full food bar, fast while there's
// saturation and slow after) heals 25% more each time (level II: 50%), for the same hunger.
@Mixin(FoodData.class)
public abstract class FoodDataMixin {

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;heal(F)V"))
    private void capitalism$firstAid(ServerPlayer player, float amount) {
        int level = Skills.level(player, Skill.FIRST_AID_BASICS);
        player.heal(level > 0 ? amount * (1.0F + 0.25F * level) : amount);
    }

    // Before the game starts (core/WorldStart) food doesn't go down: whatever this tick took (healing from a full bar,
    // exhaustion turned into hunger) is put back. (Starving at 0 still hurts, as it always does.)
    @org.spongepowered.asm.mixin.Shadow private int foodLevel;
    @org.spongepowered.asm.mixin.Shadow private float saturationLevel;
    @org.spongepowered.asm.mixin.Shadow private float exhaustionLevel;
    @org.spongepowered.asm.mixin.Unique private int capitalism$food = -1;
    @org.spongepowered.asm.mixin.Unique private float capitalism$saturation;

    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @At("HEAD"))
    private void capitalism$frozenBefore(ServerPlayer player, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        this.capitalism$food = com.alexh.capitalism.core.WorldStart.needsFrozen(player) ? this.foodLevel : -1;
        this.capitalism$saturation = this.saturationLevel;
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @At("RETURN"))
    private void capitalism$frozenAfter(ServerPlayer player, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (this.capitalism$food < 0) return;
        this.foodLevel = Math.max(this.foodLevel, this.capitalism$food);
        this.saturationLevel = Math.max(this.saturationLevel, this.capitalism$saturation);
        this.exhaustionLevel = 0.0F;
    }
}
