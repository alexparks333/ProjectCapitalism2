package com.alexh.capitalism.cards;

import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.friendsville.IslandNpc;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

// Selling cards back to Shellby (Friendsville.md > The Card Shop): hold them and right-click him for his price,
// sneak and right-click to sell the whole stack in your hand. A Common 2 nuggets, an Uncommon 3, a Rare 2 gold, an Epic
// 30 gold, a Secret Rare 50 gold (a pack sells back for about 80% of its price, on average); a numbered one far more (Serial.sellPrice), and its serial goes back in the pool (SerialPool) for someone else
// to pull. Not a shop price (that's what he PAYS), so not through NpcPricing.
public final class CardSellBack {

    private CardSellBack() {
    }

    public static int price(TradingCard card) {
        return switch (card.rarity()) {
            case COMMON -> 2;
            case UNCOMMON -> 3;
            case RARE -> 2 * GoldMoney.INGOT;
            case EPIC -> 30 * GoldMoney.INGOT;
            case SECRET -> 50 * GoldMoney.INGOT;
        };
    }

    // true if the player was holding a card (and Shellby dealt with it)
    public static boolean talk(ServerPlayer player, IslandNpc shellby) {
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(stack.getItem() instanceof CardItems.Card c)) return false;
        Serial serial = SerialPool.of(stack);
        int each = serial != null ? serial.sellPrice(c.card.rarity() == CardRarity.SECRET) : price(c.card);
        int count = stack.getCount();
        String what = serial != null ? c.card.title + " " + serial.label() : count + " " + c.card.title + (count == 1 ? "" : "s");
        if (!player.isShiftKeyDown()) {
            shellby.say(player, (serial != null ? "Ooh, a " + serial.name() + " " + what + "! " : "")
                + "I'll give you " + GoldMoney.format((long) each * count) + " for " + (serial != null ? "it" : what)
                + ". Sneak and right-click me to sell" + (serial != null ? " (its number goes back in the pool for someone else to pull)." : "."));
            return true;
        }
        long pay = (long) each * count;
        stack.shrink(count);
        if (serial != null) SerialPool.get(player.level().getServer()).release(c.card, serial);
        GoldMoney.give(player, pay);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.2F);
        shellby.say(player, "Pleasure doing business! " + GoldMoney.format(pay) + " for " + what + ".");
        return true;
    }
}
