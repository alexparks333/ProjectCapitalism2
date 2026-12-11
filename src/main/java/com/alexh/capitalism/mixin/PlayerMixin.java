package com.alexh.capitalism.mixin;

import com.alexh.capitalism.librarian.Skill;
import com.alexh.capitalism.librarian.Skills;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Trail Rations (a skill book lesson, librarian/Skill): while sprinting you get hungry 30% slower (level II: 60%).
// Island Time (Coco Loco): half as hungry, always.
// And eating with room in a Balanced diet's bonus drumstick (canEat).
@Mixin(Player.class)
public abstract class PlayerMixin {

    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float capitalism$trailRations(float amount) {
        Player self = (Player) (Object) this;
        // before the game starts (core/WorldStart) food doesn't go down
        if (com.alexh.capitalism.core.WorldStart.needsFrozen(self)) return 0.0F;
        // Island Time (a Coco Loco): you get hungry half as fast, whatever you're doing
        if (self.hasEffect(com.alexh.capitalism.core.ModEffects.ISLAND_TIME)) amount *= 0.5F;
        if (!self.isSprinting()) return amount;
        // Second Wind (a Trail Mix Bar): sprinting costs no hunger at all
        if (self.hasEffect(com.alexh.capitalism.core.ModEffects.SECOND_WIND)) return 0.0F;
        int level = Skills.level(self, Skill.TRAIL_RATIONS);
        return level > 0 ? amount * (1.0F - 0.3F * level) : amount;
    }

    // You can eat ordinary food only while you're below YOUR food bar's top, not vanilla's 20 (Wellness.md):
    //  - a Balanced diet makes the bar 22 (an 11th drumstick): vanilla would stop you at 20 of 22;
    //  - a Poor diet makes it 18 (or less): vanilla would let you eat at 18, and the bar is cut back to 18 at once, so
    //    the food was simply wasted.
    // Always-edible food (every Gourmet dish and Cook-made food, golden apples...) skips this: eaten with the bar full it
    // fills the gold drumsticks (GourmetFood). Creative is left alone.
    // Both sides ask (your client decides whether to start eating), so each reads the top it knows: the server's
    // ThirstData, the client's copy synced to it (player/ClientThirstData). The bonus drumstick then fills from the meal
    // (ThirstData.fillBonusFood).
    @org.spongepowered.asm.mixin.injection.Inject(method = "canEat", at = @At("RETURN"), cancellable = true)
    private void capitalism$eatUpToYourOwnTop(boolean canAlwaysEat, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (canAlwaysEat || self.getAbilities().invulnerable) return;
        int cap = self instanceof net.minecraft.server.level.ServerPlayer
            ? self.getData(com.alexh.capitalism.core.ModAttachments.THIRST.get()).foodCap
            : com.alexh.capitalism.player.ClientThirstData.foodCap;
        cir.setReturnValue(self.getFoodData().getFoodLevel() < cap);
    }
}
