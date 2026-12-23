package com.alexh.capitalism.mixin;

import com.alexh.capitalism.librarian.Skill;
import com.alexh.capitalism.librarian.Skills;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Fisherman's Patience (a skill book lesson, librarian/Skill): fish bite faster, like Lure I (level II: Lure II). Lure
// takes 5 seconds off the wait per level; this adds the same on top of the rod's own Lure.
@Mixin(FishingRodItem.class)
public abstract class FishingRodItemMixin {

    // the most a cast's wait can be cut by, in seconds (see below)
    private static final float MAX_LURE_SECONDS = 25.0F;

    @ModifyExpressionValue(method = "use", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFishingTimeReduction(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;)F"))
    private float capitalism$patience(float seconds, @Local(argsOnly = true) Player player, @Local(argsOnly = true) net.minecraft.world.InteractionHand hand) {
        // Quick Bite (an Angler's Fish Pie): like one more level of Lure
        float quickBite = player.hasEffect(com.alexh.capitalism.core.ModEffects.QUICK_BITE) ? 5.0F : 0.0F;
        // Feeding Time (a Catfish Roll): 5 seconds more, its own (stacks with Quick Bite)
        if (player.hasEffect(com.alexh.capitalism.core.ModEffects.FEEDING_TIME)) quickBite += 5.0F;
        // Old Faithful (the Ol' Mayor's rod, town/OlMayorItems): like Lure II
        float faithful = com.alexh.capitalism.town.OlMayorItems.OldFaithful.is(player.getItemInHand(hand))
            ? com.alexh.capitalism.town.OlMayorItems.OldFaithful.LURE_SECONDS : 0.0F;
        // capped at 25 s: vanilla rolls the wait as 5-30 s minus this, and at 30 s or more it never comes up above 0, so
        // NOTHING ever bites (Lure III + Fisherman's Patience II + Quick Bite is exactly 30)
        return Math.min(MAX_LURE_SECONDS, seconds + 5.0F * Skills.level(player, Skill.FISHERMANS_PATIENCE) + quickBite + faithful);
    }
}
