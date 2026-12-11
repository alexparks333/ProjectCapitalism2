package com.alexh.capitalism.friendsville;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

// The Shark Whistle (Friendsville.md > The Shark Whistle; a Pet Trainer makes it from Meg Teeth: recipe
// data/capitalism/recipe/shark_whistle.json). Blow it in the water and a Megalodon Pup (MegalodonPup) rises under you,
// with you on its back. Blow it again while riding and it sinks away. Never used up; a few seconds between calls.
public class SharkWhistleItem extends Item {

    static final int COOLDOWN = 3 * 20;

    public SharkWhistleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.2F, 1.6F);
        // already riding one: send it off
        if (player.getVehicle() instanceof MegalodonPup) {
            player.stopRiding();
            sp.getCooldowns().addCooldown(stack, COOLDOWN);
            return InteractionResult.SUCCESS;
        }
        if (!MegalodonPup.callUp(sp)) {
            sp.sendOverlayMessage(Component.literal("Nothing answers. Blow it in the water.").withStyle(ChatFormatting.AQUA));
            return InteractionResult.FAIL;
        }
        sp.sendOverlayMessage(Component.literal("Left-click: bite · Jump (hold): breach · Sneak: get off").withStyle(ChatFormatting.AQUA));
        sp.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }
}
