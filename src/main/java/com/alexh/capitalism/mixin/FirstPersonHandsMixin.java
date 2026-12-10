package com.alexh.capitalism.mixin;

import com.alexh.capitalism.cases.Knives;
import com.alexh.capitalism.client.KnifeInspect;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// In first person, a knife in your main hand (cases/Knives) is held IN YOUR HAND: instead of the game's held item (no
// arm), client/KnifeInspect.render draws your arm, posed as an empty hand, and the knife in its fist, moving with it.
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {

    @Shadow
    private void renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState player) {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void capitalism$knifeInHand(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTick, float pitch,
                                        InteractionHand hand, float swing, ItemStack stack, float equip, PoseStack pose,
                                        SubmitNodeCollector collector, int light, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (hand != InteractionHand.MAIN_HAND || !Knives.isKnife(stack) || mc.player == null) return;
        ci.cancel();
        if (mc.player.isInvisible()) return;
        HumanoidArm arm = mc.player.getMainArm();
        KnifeInspect.render(pose, collector, light, arm, stack, equip, swing, () -> this.renderPlayerHand(pose, collector, light, arm, player));
    }
}
