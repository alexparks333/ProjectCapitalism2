package com.alexh.capitalism.cards;

import com.alexh.capitalism.economy.GoldMoney;
import net.minecraft.world.item.ItemStack;

// What Shellby pays for cards (Friendsville.md > The Card Shop): you sell them in bulk in his shop's sell screen
// (CardSellMenu). A Common 1 nugget, an Uncommon 2, a Rare 1 gold, an Epic 30 gold, a Secret Rare 100 gold
// A numbered one far more (Serial.sellPrice), and its serial goes back in
// the pool (SerialPool) for someone else to pull. Not a shop price (that's what he PAYS), so not through NpcPricing.
public final class CardSellBack {

    private CardSellBack() {
    }

    public static int price(TradingCard card) {
        return switch (card.rarity()) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> GoldMoney.INGOT;
            case EPIC -> 30 * GoldMoney.INGOT;
            case SECRET -> 100 * GoldMoney.INGOT;
            case ULTRA -> 1000 * GoldMoney.INGOT;
        };
    }

    // what he pays for this stack, in nuggets (0 if it isn't a card). Works on the client too (the sell screen's total).
    public static long value(ItemStack stack) {
        if (!(stack.getItem() instanceof CardItems.Card c)) return 0;
        Serial serial = SerialPool.of(stack);
        int each = serial != null ? serial.sellPrice(c.card.rarity()) : price(c.card);
        return (long) each * stack.getCount();
    }
}
