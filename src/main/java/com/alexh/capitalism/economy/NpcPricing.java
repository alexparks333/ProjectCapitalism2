package com.alexh.capitalism.economy;

import com.alexh.capitalism.weaponsmith.Socketing;
import net.minecraft.world.entity.player.Player;

// Prices a player pays when BUYING from an NPC shop (npc/NpcShops). Every NPC shop must get its prices from here,
// so the NPC markup and anything that changes prices (an Emerald in an armor socket: 7.5% off per piece, see
// weaponsmith/Socketing; the Merchant's Ledger skill book: 7.5% off, 15% at level II; a festival sale day, calendar/Festival:
// Founders' Day 20% off, Frost Fair 15%) always apply. Player-run Shopfronts are NOT NPCs: they keep the owner's prices.
public final class NpcPricing {

    // NPCs are a fallback for when no player with the job is online: they charge 50% more than a fair player price,
    // so buying from a real player is always the better deal
    public static final double NPC_MARKUP = 1.5;

    // The regular town NPCs (the job NPCs: Weaponsmith, Cook...; the shopkeepers: the Butcher, the Boat Master; the
    // Enchanter's table; the Fisherman's plaques) charge 1.75 times that on top: 2.625x fair. Their prices are set for
    // it; the server's townNpcPriceMultiplier (1 by default) changes them from there.
    public static final double TOWN_NPC_MARKUP = NPC_MARKUP * 1.75;

    // a regular town NPC's whole markup: TOWN_NPC_MARKUP times the server's townNpcPriceMultiplier
    public static double markup() {
        return TOWN_NPC_MARKUP * com.alexh.capitalism.core.CapitalismConfig.get(com.alexh.capitalism.core.CapitalismConfig.NPC_PRICE_MULTIPLIER);
    }

    // The special NPCs: the Traveling Merchant and Friendsville's shops (Shellby's Card Shop, the Coconut Shack). Just
    // the 50% markup, and townNpcPriceMultiplier doesn't touch them. Discounts still apply.
    public static boolean specialShop(String shop) {
        return shop.startsWith(com.alexh.capitalism.npc.NpcShops.ISLAND_CARDS) || shop.startsWith(com.alexh.capitalism.npc.NpcShops.ISLAND_BAR);
    }

    // what this player pays at this NPC shop (npc/NpcShops key): a special shop's price or a regular town NPC's
    public static long shopPrice(String shop, long fairNuggets, Player buyer) {
        return specialShop(shop) ? specialNpcPrice(fairNuggets, buyer) : npcPrice(fairNuggets, buyer);
    }

    // what this player pays a special NPC (the Traveling Merchant, Friendsville's shops): fair x1.5, then their discount
    public static long specialNpcPrice(long fairNuggets, Player buyer) {
        if (fairNuggets <= 0) return 0;
        return Math.max(1, Math.round(fairNuggets * NPC_MARKUP * (1.0 - discount(buyer))));
    }

    // the least anyone could ever pay a special NPC for this (every discount at once)
    public static long lowestSpecialNpcPrice(long fairNuggets) {
        if (fairNuggets <= 0) return 0;
        return Math.max(1, Math.round(fairNuggets * NPC_MARKUP * (1.0 - maxDiscount())));
    }

    private NpcPricing() {
    }

    // All discounts together never take more than this off (so an NPC never sells below fair x1.05: always dearer than a
    // real player, and no NPC-bought thing can be resold at a profit)
    public static final double MAX_TOTAL_DISCOUNT = 0.30;

    // Share of the price taken off for this player (0.075 per Emerald-socketed armor piece worn, the Merchant's Ledger, a
    // festival sale, Silver Tongue), capped at MAX_TOTAL_DISCOUNT
    public static double discount(Player buyer) {
        return Math.min(MAX_TOTAL_DISCOUNT, Socketing.armorWith(buyer, Socketing.Gem.EMERALD) * Socketing.EMERALD_DISCOUNT_PER_PIECE
            + com.alexh.capitalism.librarian.Skills.level(buyer, com.alexh.capitalism.librarian.Skill.MERCHANTS_LEDGER) * 0.075
            + com.alexh.capitalism.calendar.Festival.npcDiscount(buyer.level())
            + (buyer.hasEffect(com.alexh.capitalism.core.ModEffects.SILVER_TONGUE) ? SILVER_TONGUE_DISCOUNT : 0));
    }

    // Silver Tongue (a Haggler's Highball): 10% off
    public static final double SILVER_TONGUE_DISCOUNT = 0.10;

    // What this player pays a regular town NPC for something whose fair (player) price is fairNuggets: the markup, then their
    // discount. In gold nuggets (9 = 1 gold, see GoldMoney). Never below 1 nugget.
    public static long npcPrice(long fairNuggets, Player buyer) {
        if (fairNuggets <= 0) return 0;
        return Math.max(1, Math.round(fairNuggets * markup() * (1.0 - discount(buyer))));
    }

    // The biggest discount anyone could ever have: 4 Emerald-socketed armor pieces, the Merchant's Ledger at level II and
    // the best festival sale on the calendar
    public static double maxDiscount() {
        double festival = 0;
        for (com.alexh.capitalism.calendar.Festival f : com.alexh.capitalism.calendar.Festival.values()) festival = Math.max(festival, f.npcDiscount);
        return Math.min(MAX_TOTAL_DISCOUNT, 4 * Socketing.EMERALD_DISCOUNT_PER_PIECE + 2 * 0.075 + festival + SILVER_TONGUE_DISCOUNT);
    }

    // The least anyone could ever pay a regular town NPC for this (with every discount at once). The Banker never pays more than this
    // for anything an NPC sells (economy/BankerEvents), so buying from an NPC to sell to the bank can't make money.
    public static long lowestNpcPrice(long fairNuggets) {
        if (fairNuggets <= 0) return 0;
        return Math.max(1, Math.round(fairNuggets * markup() * (1.0 - maxDiscount())));
    }

    // Grandpa Phoenix's crate keys (cases/PhoenixQuest.keyPrice): the NPC markup only. No townNpcPriceMultiplier and NO
    // discounts: each key's fair price (Crates.Kind) is set so it costs just 2 gold more than its crate pays at the Banker
    // on average, so a discount would let keys print money.
    public static long keyPrice(long fairNuggets, Player buyer) {
        return lowestKeyPrice(fairNuggets);
    }

    // what a key costs anyone (the same for everybody)
    public static long lowestKeyPrice(long fairNuggets) {
        if (fairNuggets <= 0) return 0;
        return Math.max(1, Math.round(fairNuggets * NPC_MARKUP));
    }
}
