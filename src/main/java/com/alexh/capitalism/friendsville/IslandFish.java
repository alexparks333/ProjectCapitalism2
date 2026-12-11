package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.fishing.FishMarket;
import com.alexh.capitalism.fishing.RareCatch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

// Salty at Salty's Bait & Tackle (Friendsville.md > Island fish): the only one who buys Friendsville's own rare fish
// (fishing/RareCatch.ISLAND; they bite only in Friendsville's sea, with Luck of the Sea, like every rare catch).
// Right-click him with island fish on you and he buys every one (FishMarket.valueOf: the heavier, the more);
// without any, he tells you what bites here and when. The town's Fisherman won't take them.
public final class IslandFish {

    private IslandFish() {
    }

    static boolean islandFish(ItemStack s) {
        RareCatch kind = FishMarket.catchOf(s);
        return kind != null && kind.island();
    }

    static void talk(ServerPlayer player, IslandNpc salty) {
        long total = 0;
        int n = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            if (!islandFish(s)) continue;
            total += FishMarket.valueOf(s) * s.getCount();
            n += s.getCount();
            s.setCount(0);
        }
        if (n > 0) {
            player.getInventory().setChanged();
            GoldMoney.give(player, total);
            player.level().playSound(null, salty.blockPosition(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 1.0F, 0.9F);
            salty.say(player, (n == 1 ? "Now that's a fish!" : n + " beauties!") + " Here's " + GoldMoney.format(total) + " for 'em.");
            return;
        }
        salty.say(player, "Our sea's got fish you'll never see on the mainland. Bring me any and I'll pay well. Here's what bites (Luck of the Sea on your rod, mind):");
        for (RareCatch c : RareCatch.ISLAND) {
            player.sendSystemMessage(c.tier().paint(Component.literal("  " + c.title))
                .append(Component.literal(" — " + c.hint()).withStyle(ChatFormatting.GRAY)));
        }
    }
}
