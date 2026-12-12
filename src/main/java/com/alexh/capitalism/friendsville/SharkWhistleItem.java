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
// with you on its back. Blow it again while riding and it sinks away. Never used up, but it answers only once every
// 3.5 minutes (kept on the player, so relogging doesn't reset it).
public class SharkWhistleItem extends Item {

    // between calls: 3.5 minutes
    static final int COOLDOWN = 210 * 20;
    static final String LAST_CALL = "capitalism_shark_whistle_last";

    public SharkWhistleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.2F, 1.6F);
        // already riding one: send it off (that's free)
        if (player.getVehicle() instanceof MegalodonPup) {
            player.stopRiding();
            return InteractionResult.SUCCESS;
        }
        long now = level.getGameTime(), last = sp.getPersistentData().getLongOr(LAST_CALL, Long.MIN_VALUE / 2);
        long left = COOLDOWN - (now - last);
        if (left > 0 && now >= last) {
            sp.getCooldowns().addCooldown(stack, (int) left);
            long secs = (left + 19) / 20;
            sp.sendOverlayMessage(Component.literal("Your pup's still resting: " + (secs / 60) + ":" + String.format("%02d", secs % 60) + " to go.").withStyle(ChatFormatting.AQUA));
            return InteractionResult.FAIL;
        }
        if (!MegalodonPup.callUp(sp)) {
            sp.sendOverlayMessage(Component.literal("Nothing answers. Blow it in the water.").withStyle(ChatFormatting.AQUA));
            return InteractionResult.FAIL;
        }
        sp.getPersistentData().putLong(LAST_CALL, now);
        sp.sendOverlayMessage(Component.literal("Left-click: bite · Jump (hold): breach · Sneak: get off").withStyle(ChatFormatting.AQUA));
        sp.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }
}
